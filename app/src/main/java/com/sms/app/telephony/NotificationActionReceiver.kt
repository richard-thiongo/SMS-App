package com.sms.app.telephony

import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import com.sms.app.data.SmsPreferences
import com.sms.app.model.AddressUtils

class NotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_MARK_READ = "com.sms.app.ACTION_NOTIFICATION_MARK_READ"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_MARK_READ) return
        val threadKey = intent.getStringExtra(IncomingSmsHandler.EXTRA_THREAD_KEY).orEmpty()
        val address = intent.getStringExtra(IncomingSmsHandler.EXTRA_OPEN_ADDRESS).orEmpty()

        val prefs = SmsPreferences(context)
        val normalizedKey = threadKey.ifEmpty { AddressUtils.normalizeKey(address) }

        if (normalizedKey.isNotEmpty()) {
            // Mark matching unread provider messages as read
            val idsToMark = mutableListOf<String>()
            val sysIdsToUpdate = mutableListOf<String>()

            runCatching {
                context.contentResolver.query(
                    Telephony.Sms.Inbox.CONTENT_URI,
                    arrayOf(Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.READ),
                    "${Telephony.Sms.READ} = 0",
                    null,
                    null
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(Telephony.Sms._ID)
                    val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                    while (cursor.moveToNext()) {
                        val rowAddr = if (addrIdx >= 0) cursor.getString(addrIdx).orEmpty() else ""
                        if (AddressUtils.normalizeKey(rowAddr) == normalizedKey) {
                            val rawId = if (idIdx >= 0) cursor.getLong(idIdx).toString() else continue
                            idsToMark += "sys_$rawId"
                            sysIdsToUpdate += rawId
                        }
                    }
                }
            }

            if (idsToMark.isNotEmpty()) {
                prefs.markMessagesRead(idsToMark)
            }

            if (sysIdsToUpdate.isNotEmpty() && isDefaultSmsApp(context)) {
                for (rawId in sysIdsToUpdate) {
                    runCatching {
                        val values = ContentValues().apply {
                            put(Telephony.Sms.READ, 1)
                            put(Telephony.Sms.SEEN, 1)
                        }
                        context.contentResolver.update(
                            Telephony.Sms.CONTENT_URI.buildUpon().appendPath(rawId).build(),
                            values,
                            null,
                            null
                        )
                    }
                }
            }
        }

        IncomingSmsHandler.cancelNotificationForThread(context, normalizedKey, address)
        SmsEventBus.notifyChanged()
    }

    private fun isDefaultSmsApp(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_SMS) == true
        } else {
            Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
        }
    }
}
