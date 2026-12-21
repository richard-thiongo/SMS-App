package com.sms.app.telephony

import android.app.Activity
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import com.sms.app.model.SendStatus
import java.util.concurrent.ConcurrentHashMap

class SmsSentStatusReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_SMS_SENT = "com.sms.app.ACTION_SMS_SENT"
        const val ACTION_SMS_DELIVERED = "com.sms.app.ACTION_SMS_DELIVERED"
        const val EXTRA_LOCAL_ID = "extra_local_id"
        const val EXTRA_PROVIDER_URI = "extra_provider_uri"

        // If any part of a multipart SMS fails, keep the whole message as FAILED
        private val failedMessageIds = ConcurrentHashMap.newKeySet<String>()
    }

    override fun onReceive(context: Context, intent: Intent) {
        val localId = intent.getStringExtra(EXTRA_LOCAL_ID) ?: return
        val uriString = intent.getStringExtra(EXTRA_PROVIDER_URI)
        val rawUri = uriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val canonicalUri = rawUri?.let { uri ->
            runCatching {
                val id = ContentUris.parseId(uri)
                ContentUris.withAppendedId(Telephony.Sms.CONTENT_URI, id)
            }.getOrDefault(uri)
        }

        when (intent.action) {
            ACTION_SMS_SENT -> {
                val succeeded = resultCode == Activity.RESULT_OK
                if (!succeeded) {
                    failedMessageIds.add(localId)
                }
                val newStatus = if (succeeded && localId !in failedMessageIds) {
                    SendStatus.SENT
                } else {
                    SendStatus.FAILED
                }

                SmsEventBus.updateTransientStatus(localId, newStatus)

                if (canonicalUri != null && isDefaultSmsApp(context)) {
                    val type = if (newStatus == SendStatus.SENT) {
                        Telephony.Sms.MESSAGE_TYPE_SENT
                    } else {
                        Telephony.Sms.MESSAGE_TYPE_FAILED
                    }
                    runCatching {
                        val values = ContentValues().apply {
                            put(Telephony.Sms.TYPE, type)
                        }
                        context.contentResolver.update(canonicalUri, values, null, null)
                    }
                }
                SmsEventBus.notifyChanged()
            }

            ACTION_SMS_DELIVERED -> {
                if (resultCode == Activity.RESULT_OK && localId !in failedMessageIds) {
                    SmsEventBus.updateTransientStatus(localId, SendStatus.DELIVERED)
                    if (canonicalUri != null && isDefaultSmsApp(context)) {
                        runCatching {
                            val values = ContentValues().apply {
                                put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_COMPLETE)
                            }
                            context.contentResolver.update(canonicalUri, values, null, null)
                        }
                    }
                    SmsEventBus.notifyChanged()
                }
            }
        }
    }

    private fun isDefaultSmsApp(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_SMS) == true
        } else {
            Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
        }
    }
}
