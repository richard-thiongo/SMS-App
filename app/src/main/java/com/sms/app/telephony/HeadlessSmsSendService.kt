package com.sms.app.telephony

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.telephony.TelephonyManager

/**
 * Required service component for Default SMS App (ROLE_SMS) quick-reply eligibility.
 */
class HeadlessSmsSendService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == TelephonyManager.ACTION_RESPOND_VIA_MESSAGE) {
            val uri = intent.data
            val body = intent.getStringExtra(Intent.EXTRA_TEXT)
            val recipient = uri?.schemeSpecificPart?.substringBefore('?')
            if (!recipient.isNullOrBlank() && !body.isNullOrBlank()) {
                val repo = SmsRepository(applicationContext)
                val sims = repo.getActiveSimCards()
                repo.sendSms(
                    recipient = recipient,
                    body = body,
                    selectedSim = sims.firstOrNull(),
                    preferredSlot = sims.firstOrNull()?.slot ?: com.sms.app.model.SimSlot.SIM_1
                )
            }
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }
}
