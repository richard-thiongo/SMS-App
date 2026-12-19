package com.sms.app.telephony

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Telephony
import android.telephony.SubscriptionManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sms.app.MainActivity
import com.sms.app.R
import com.sms.app.data.SmsPreferences
import com.sms.app.model.AddressUtils
import com.sms.app.model.MessageDirection
import com.sms.app.model.SimSlot
import com.sms.app.model.SmsMessageItem
import com.sms.app.mpesa.MpesaBalanceParser
import java.util.UUID

internal object IncomingSmsHandler {

    private const val CHANNEL_ID = "sms_incoming_channel"
    const val EXTRA_OPEN_ADDRESS = "com.sms.app.EXTRA_OPEN_ADDRESS"
    const val EXTRA_OPEN_SIM_SLOT = "com.sms.app.EXTRA_OPEN_SIM_SLOT"

    fun handleIncoming(context: Context, intent: Intent, writeToSystemInbox: Boolean) {
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        val subId = extractSubscriptionId(intent)
        val simSlot = resolveSlot(context, subId, intent)

        // Group multipart PDUs by originating address
        val grouped = linkedMapOf<String, StringBuilder>()
        var timestamp = System.currentTimeMillis()
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress ?: "Unknown"
            val builder = grouped.getOrPut(sender) { StringBuilder() }
            builder.append(sms.displayMessageBody ?: sms.messageBody ?: "")
            if (sms.timestampMillis > 0) {
                timestamp = sms.timestampMillis
            }
        }

        val prefs = SmsPreferences(context)
        var anyAccepted = false

        for ((sender, bodyBuilder) in grouped) {
            if (prefs.isSenderBlocked(sender)) {
                continue
            }
            anyAccepted = true
            val body = bodyBuilder.toString()
            if (writeToSystemInbox) {
                runCatching {
                    val values = ContentValues().apply {
                        put(Telephony.Sms.ADDRESS, sender)
                        put(Telephony.Sms.BODY, body)
                        put(Telephony.Sms.DATE, timestamp)
                        put(Telephony.Sms.READ, 0)
                        put(Telephony.Sms.SEEN, 0)
                        if (subId > 0) {
                            put("sub_id", subId)
                        }
                    }
                    context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
                }
            } else {
                val isMpesa = MpesaBalanceParser.isMpesaMessage(sender, body)
                val item = SmsMessageItem(
                    id = "inc_${UUID.randomUUID()}",
                    address = sender,
                    displayName = sender,
                    body = body,
                    timestampMillis = timestamp,
                    direction = MessageDirection.INCOMING,
                    simSlot = simSlot,
                    subscriptionId = subId,
                    isUnread = true,
                    isMpesaMessage = isMpesa,
                    balanceRanges = if (isMpesa) MpesaBalanceParser.findBalanceRanges(sender, body) else emptyList()
                )
                SmsEventBus.addTransientMessage(item)
            }

            if (writeToSystemInbox) {
                postNotification(context, sender, body, simSlot)
            }
        }

        if (anyAccepted) {
            SmsEventBus.notifyChanged()
        }
    }

    private fun extractSubscriptionId(intent: Intent): Int {
        val keys = listOf(
            SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX,
            "subscription",
            "android.telephony.extra.SUBSCRIPTION_INDEX",
            "sub_id",
            "simId"
        )
        for (key in keys) {
            if (intent.hasExtra(key)) {
                val value = intent.getIntExtra(key, -1)
                if (value > 0) return value
                val longVal = intent.getLongExtra(key, -1L).toInt()
                if (longVal > 0) return longVal
            }
        }
        return -1
    }

    private fun resolveSlot(context: Context, subId: Int, intent: Intent): SimSlot {
        if (subId > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val slotIndex = runCatching { SubscriptionManager.getSlotIndex(subId) }
                .getOrDefault(SubscriptionManager.INVALID_SIM_SLOT_INDEX)
            if (slotIndex >= 0) return SimSlot.fromSlotIndex(slotIndex)
        }
        val slotExtra = intent.getIntExtra("slot", intent.getIntExtra("phone", -1))
        if (slotExtra >= 0) return SimSlot.fromSlotIndex(slotExtra)
        return SimSlot.UNKNOWN
    }

    private fun postNotification(context: Context, sender: String, body: String, simSlot: SimSlot) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "SMS Messages",
            NotificationManager.IMPORTANCE_HIGH
        )
        manager.createNotificationChannel(channel)

        val threadKey = AddressUtils.normalizeKey(sender).ifEmpty { sender }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.sms.app.ACTION_OPEN_THREAD_$threadKey"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ADDRESS, sender)
            putExtra(EXTRA_OPEN_SIM_SLOT, simSlot.slotNumber)
        }
        val pending = PendingIntent.getActivity(
            context,
            threadKey.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (simSlot != SimSlot.UNKNOWN) "$sender (${simSlot.label})" else sender
        val safeBody = MpesaBalanceParser.redactBalancesForNotification(sender, body)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(safeBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setColor(0xFFFF0000.toInt())
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        NotificationManagerCompat.from(context).notify(sender.hashCode(), notification)
    }
}

class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_DELIVER_ACTION) {
            IncomingSmsHandler.handleIncoming(context, intent, writeToSystemInbox = true)
        }
    }
}
