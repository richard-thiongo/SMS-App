package com.sms.app.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.app.role.RoleManager
import android.provider.Telephony

/**
 * Fallback incoming SMS receiver when the app is NOT yet set as the device's Default SMS app.
 * Prevents duplicates by skipping when this app already holds ROLE_SMS (handled by SmsDeliverReceiver).
 */
class SmsReceivedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (isDefaultSmsApp(context)) return
        IncomingSmsHandler.handleIncoming(context, intent, writeToSystemInbox = false)
    }

    private fun isDefaultSmsApp(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_SMS) == true
        } else {
            Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
        }
    }
}
