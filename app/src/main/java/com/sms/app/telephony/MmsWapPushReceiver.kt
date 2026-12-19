package com.sms.app.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Required receiver component for Default SMS App (ROLE_SMS) eligibility.
 */
class MmsWapPushReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SmsEventBus.notifyChanged()
    }
}
