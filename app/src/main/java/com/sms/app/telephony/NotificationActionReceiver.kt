package com.sms.app.telephony

import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.widget.Toast
import androidx.core.app.RemoteInput
import com.sms.app.data.SmsPreferences
import com.sms.app.model.AddressUtils
import com.sms.app.model.SimSlot
import java.util.concurrent.Executors

class NotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_MARK_READ = "com.sms.app.ACTION_NOTIFICATION_MARK_READ"
        const val ACTION_DIRECT_REPLY = "com.sms.app.ACTION_NOTIFICATION_DIRECT_REPLY"
        const val ACTION_COPY_OTP = "com.sms.app.ACTION_NOTIFICATION_COPY_OTP"
        const val KEY_TEXT_REPLY = "key_text_reply"
        const val EXTRA_OTP_CODE = "extra_otp_code"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val threadKey = intent.getStringExtra(IncomingSmsHandler.EXTRA_THREAD_KEY).orEmpty()
        val address = intent.getStringExtra(IncomingSmsHandler.EXTRA_OPEN_ADDRESS).orEmpty()
        val normalizedKey = threadKey.ifEmpty { AddressUtils.normalizeKey(address) }

        when (intent.action) {
            ACTION_MARK_READ -> {
                markThreadAsRead(context, normalizedKey)
                IncomingSmsHandler.cancelNotificationForThread(context, normalizedKey, address)
                SmsEventBus.notifyChanged()
            }

            ACTION_COPY_OTP -> {
                val otpCode = intent.getStringExtra(EXTRA_OTP_CODE).orEmpty()
                if (otpCode.isNotEmpty()) {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("OTP Code", otpCode))
                    Toast.makeText(context, "Copied $otpCode", Toast.LENGTH_SHORT).show()
                }
                IncomingSmsHandler.cancelNotificationForThread(context, normalizedKey, address)
            }

            ACTION_DIRECT_REPLY -> {
                val replyText = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(KEY_TEXT_REPLY)
                    ?.toString()
                    ?.trim()
                    .orEmpty()
                if (replyText.isEmpty() || address.isBlank()) {
                    IncomingSmsHandler.cancelNotificationForThread(context, normalizedKey, address)
                    return
                }

                val slotNumber = intent.getIntExtra(IncomingSmsHandler.EXTRA_OPEN_SIM_SLOT, 0)
                val preferredSlot = when (slotNumber) {
                    1 -> SimSlot.SIM_1
                    2 -> SimSlot.SIM_2
                    else -> SimSlot.SIM_1
                }

                val pendingResult = goAsync()
                val appContext = context.applicationContext
                Executors.newSingleThreadExecutor().execute {
                    try {
                        val repo = SmsRepository(appContext)
                        val simCards = repo.getActiveSimCards()
                        val selectedSim = simCards.firstOrNull { it.slot == preferredSlot }
                            ?: simCards.firstOrNull()
                        val result = repo.sendSms(
                            recipient = address,
                            body = replyText,
                            selectedSim = selectedSim,
                            preferredSlot = selectedSim?.slot ?: preferredSlot
                        )
                        markThreadAsRead(appContext, normalizedKey)
                        IncomingSmsHandler.cancelNotificationForThread(appContext, normalizedKey, address)
                        SmsEventBus.notifyChanged()
                        Handler(Looper.getMainLooper()).post {
                            val msg = if (result.isSuccess) {
                                "Reply sent"
                            } else {
                                "Failed to send reply"
                            }
                            Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private fun markThreadAsRead(context: Context, normalizedKey: String) {
        if (normalizedKey.isEmpty()) return
        val prefs = SmsPreferences(context)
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

    private fun isDefaultSmsApp(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_SMS) == true
        } else {
            Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
        }
    }
}
