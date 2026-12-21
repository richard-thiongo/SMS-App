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
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SubscriptionManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutManagerCompat
import com.sms.app.MainActivity
import com.sms.app.R
import com.sms.app.data.SmsPreferences
import com.sms.app.model.AddressUtils
import com.sms.app.model.MessageDirection
import com.sms.app.model.OtpCodeExtractor
import com.sms.app.model.SimSlot
import com.sms.app.model.SmsMessageItem
import com.sms.app.mpesa.MpesaBalanceParser
import java.util.UUID

internal object IncomingSmsHandler {

    private const val LEGACY_CHANNEL_ID = "sms_incoming_channel"
    private const val CHANNEL_ID = "sms_messages_v2"
    const val EXTRA_OPEN_ADDRESS = "com.sms.app.EXTRA_OPEN_ADDRESS"
    const val EXTRA_OPEN_SIM_SLOT = "com.sms.app.EXTRA_OPEN_SIM_SLOT"
    const val EXTRA_THREAD_KEY = "com.sms.app.EXTRA_THREAD_KEY"
    private const val NOTIF_TAG_PREFIX = "sms_thread_"

    fun notificationTag(threadKey: String): String = "$NOTIF_TAG_PREFIX$threadKey"

    fun cancelNotificationForThread(context: Context, threadKey: String, address: String? = null) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val normalizedKey = threadKey.ifEmpty {
            address?.let { AddressUtils.normalizeKey(it) }.orEmpty()
        }

        if (normalizedKey.isNotEmpty()) {
            manager.cancel(notificationTag(normalizedKey), normalizedKey.hashCode())
            manager.cancel(normalizedKey.hashCode())
        }
        if (!address.isNullOrBlank()) {
            manager.cancel(notificationTag(address), address.hashCode())
            manager.cancel(address.hashCode())
        }

        runCatching {
            val active = manager.activeNotifications
            for (sbn in active) {
                val extras = sbn.notification.extras
                val extraKey = extras?.getString(EXTRA_THREAD_KEY)
                val extraAddr = extras?.getString(EXTRA_OPEN_ADDRESS)
                val extraAddrNorm = extraAddr?.let { AddressUtils.normalizeKey(it) }
                val matches = (normalizedKey.isNotEmpty() && (
                    sbn.tag == notificationTag(normalizedKey) ||
                        sbn.id == normalizedKey.hashCode() ||
                        extraKey == normalizedKey ||
                        extraAddrNorm == normalizedKey
                    )) || (!address.isNullOrBlank() && extraAddr.equals(address, ignoreCase = true))
                if (matches) {
                    if (sbn.tag != null) {
                        manager.cancel(sbn.tag, sbn.id)
                    } else {
                        manager.cancel(sbn.id)
                    }
                }
            }
        }
    }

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

    private fun postNotification(
        context: Context,
        sender: String,
        body: String,
        simSlot: SimSlot
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_ID) }
        runCatching { ShortcutManagerCompat.removeAllDynamicShortcuts(context) }

        val channel = NotificationChannel(
            CHANNEL_ID,
            "SMS Messages",
            NotificationManager.IMPORTANCE_HIGH
        )
        manager.createNotificationChannel(channel)

        val threadKey = AddressUtils.normalizeKey(sender).ifEmpty { sender }
        val displaySender = resolveSenderDisplayName(context, sender)
        val safeBody = MpesaBalanceParser.redactBalancesForNotification(sender, body)
        val title = if (simSlot == SimSlot.SIM_1 || simSlot == SimSlot.SIM_2) {
            "$displaySender (${simSlot.label})"
        } else {
            displaySender
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.sms.app.ACTION_OPEN_THREAD_$threadKey"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ADDRESS, sender)
            putExtra(EXTRA_OPEN_SIM_SLOT, simSlot.slotNumber)
            putExtra(EXTRA_THREAD_KEY, threadKey)
        }
        val openPending = PendingIntent.getActivity(
            context,
            threadKey.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val markReadIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_MARK_READ
            putExtra(EXTRA_OPEN_ADDRESS, sender)
            putExtra(EXTRA_THREAD_KEY, threadKey)
        }
        val markReadPending = PendingIntent.getBroadcast(
            context,
            threadKey.hashCode() + 31,
            markReadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notifExtras = Bundle().apply {
            putString(EXTRA_THREAD_KEY, threadKey)
            putString(EXTRA_OPEN_ADDRESS, sender)
        }

        val notificationBuilder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_chat)
            .setContentTitle(title)
            .setContentText(safeBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setColor(0xFFFF0000.toInt())
            .setExtras(notifExtras)
            .setAutoCancel(true)
            .setContentIntent(openPending)

        // Inline direct reply action for replyable personal numbers
        if (AddressUtils.isReplyable(sender)) {
            val remoteInput = RemoteInput.Builder(NotificationActionReceiver.KEY_TEXT_REPLY)
                .setLabel("Reply")
                .build()
            val replyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_DIRECT_REPLY
                putExtra(EXTRA_OPEN_ADDRESS, sender)
                putExtra(EXTRA_THREAD_KEY, threadKey)
                putExtra(EXTRA_OPEN_SIM_SLOT, simSlot.slotNumber)
            }
            val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val replyPending = PendingIntent.getBroadcast(
                context,
                threadKey.hashCode() + 67,
                replyIntent,
                replyFlags
            )
            val replyAction = NotificationCompat.Action.Builder(
                0,
                "Reply",
                replyPending
            )
                .addRemoteInput(remoteInput)
                .setAllowGeneratedReplies(true)
                .build()
            notificationBuilder.addAction(replyAction)
        }

        // Quick OTP copy action when message contains a verification code
        val otpCode = OtpCodeExtractor.extractOtpCode(sender, body)
        if (otpCode != null) {
            val copyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_COPY_OTP
                putExtra(EXTRA_OPEN_ADDRESS, sender)
                putExtra(EXTRA_THREAD_KEY, threadKey)
                putExtra(NotificationActionReceiver.EXTRA_OTP_CODE, otpCode)
            }
            val copyPending = PendingIntent.getBroadcast(
                context,
                threadKey.hashCode() + 97,
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            notificationBuilder.addAction(0, "Copy $otpCode", copyPending)
        }

        notificationBuilder.addAction(0, "Mark as read", markReadPending)

        NotificationManagerCompat.from(context).notify(
            notificationTag(threadKey),
            threadKey.hashCode(),
            notificationBuilder.build()
        )
    }

    private fun resolveSenderDisplayName(context: Context, address: String): String {
        if (address.isBlank() || address.any { it.isLetter() }) return address
        val hasContactsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasContactsPerm) return address

        return runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(address)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
            }
        }.getOrNull() ?: address
    }
}

class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_DELIVER_ACTION) {
            IncomingSmsHandler.handleIncoming(context, intent, writeToSystemInbox = true)
        }
    }
}
