package com.sms.app.telephony

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.PendingIntent
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.sms.app.data.SmsPreferences
import com.sms.app.model.AddressUtils
import com.sms.app.model.ContactEntry
import com.sms.app.model.MessageDirection
import com.sms.app.model.SendStatus
import com.sms.app.model.SimCardInfo
import com.sms.app.model.SimSlot
import com.sms.app.model.SmsMessageItem
import com.sms.app.mpesa.MpesaBalanceParser
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

class SmsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = SmsPreferences(appContext)
    private val contactNameCache = ConcurrentHashMap<String, String>()

    companion object {
        private const val ACTION_SMS_SENT = "com.sms.app.ACTION_SMS_SENT"
        private const val ACTION_SMS_DELIVERED = "com.sms.app.ACTION_SMS_DELIVERED"
        private const val EXTRA_LOCAL_ID = "extra_local_id"
        private const val EXTRA_PROVIDER_URI = "extra_provider_uri"

        private var receiverRegistered = false
    }

    init {
        ensureSendStatusReceiverRegistered()
    }

    private fun ensureSendStatusReceiverRegistered() {
        if (receiverRegistered) return
        synchronized(Companion) {
            if (receiverRegistered) return
            val filter = IntentFilter().apply {
                addAction(ACTION_SMS_SENT)
                addAction(ACTION_SMS_DELIVERED)
            }
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    val localId = intent.getStringExtra(EXTRA_LOCAL_ID) ?: return
                    val uriString = intent.getStringExtra(EXTRA_PROVIDER_URI)
                    val providerUri = uriString?.let { runCatching { Uri.parse(it) }.getOrNull() }

                    when (intent.action) {
                        ACTION_SMS_SENT -> {
                            val newStatus = if (resultCode == Activity.RESULT_OK) {
                                SendStatus.SENT
                            } else {
                                SendStatus.FAILED
                            }
                            SmsEventBus.updateTransientStatus(localId, newStatus)
                            if (providerUri != null && isDefaultSmsApp()) {
                                val type = if (newStatus == SendStatus.SENT) {
                                    Telephony.Sms.MESSAGE_TYPE_SENT
                                } else {
                                    Telephony.Sms.MESSAGE_TYPE_FAILED
                                }
                                runCatching {
                                    val values = ContentValues().apply {
                                        put(Telephony.Sms.TYPE, type)
                                    }
                                    appContext.contentResolver.update(providerUri, values, null, null)
                                }
                                SmsEventBus.notifyChanged()
                            }
                        }

                        ACTION_SMS_DELIVERED -> {
                            if (resultCode == Activity.RESULT_OK) {
                                SmsEventBus.updateTransientStatus(localId, SendStatus.DELIVERED)
                                if (providerUri != null && isDefaultSmsApp()) {
                                    runCatching {
                                        val values = ContentValues().apply {
                                            put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_COMPLETE)
                                        }
                                        appContext.contentResolver.update(providerUri, values, null, null)
                                    }
                                    SmsEventBus.notifyChanged()
                                }
                            }
                        }
                    }
                }
            }
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
    }

    fun hasCoreSmsPermissions(): Boolean {
        return hasPermission(Manifest.permission.READ_SMS) &&
            hasPermission(Manifest.permission.RECEIVE_SMS) &&
            hasPermission(Manifest.permission.SEND_SMS)
    }

    fun hasPhoneStatePermission(): Boolean {
        return hasPermission(Manifest.permission.READ_PHONE_STATE)
    }

    fun isDefaultSmsApp(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = appContext.getSystemService(RoleManager::class.java)
            roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
        } else {
            Telephony.Sms.getDefaultSmsPackage(appContext) == appContext.packageName
        }
    }

    fun createDefaultSmsRoleIntent(): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = appContext.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_SMS)) {
                roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
            } else {
                null
            }
        } else {
            Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
                putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, appContext.packageName)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun getActiveSimCards(): List<SimCardInfo> {
        if (!hasPhoneStatePermission()) return emptyList()
        val subManager = appContext.getSystemService(SubscriptionManager::class.java) ?: return emptyList()
        val list: List<SubscriptionInfo> = runCatching {
            subManager.activeSubscriptionInfoList.orEmpty()
        }.getOrDefault(emptyList())

        return list
            .map { info ->
                val slot = SimSlot.fromSlotIndex(info.simSlotIndex)
                val carrier = info.displayName?.toString()?.takeIf { it.isNotBlank() }
                    ?: info.carrierName?.toString()?.takeIf { it.isNotBlank() }
                    ?: slot.label
                val number = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    runCatching { subManager.getPhoneNumber(info.subscriptionId) }.getOrNull()
                } else {
                    @Suppress("DEPRECATION")
                    info.number
                }
                SimCardInfo(
                    slot = slot,
                    subscriptionId = info.subscriptionId,
                    carrierName = carrier,
                    phoneNumber = number?.takeIf { it.isNotBlank() }
                )
            }
            .sortedBy { it.slot.slotNumber }
    }

    fun resolveSimSlot(subscriptionId: Int, simCards: List<SimCardInfo>): Pair<SimSlot, String?> {
        if (subscriptionId > 0) {
            val matched = simCards.firstOrNull { it.subscriptionId == subscriptionId }
            if (matched != null) {
                return matched.slot to matched.carrierName
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val slotIndex = runCatching { SubscriptionManager.getSlotIndex(subscriptionId) }
                    .getOrDefault(SubscriptionManager.INVALID_SIM_SLOT_INDEX)
                if (slotIndex >= 0) {
                    val slot = SimSlot.fromSlotIndex(slotIndex)
                    return slot to simCards.firstOrNull { it.slot == slot }?.carrierName
                }
            }
        }
        return SimSlot.UNKNOWN to null
    }

    fun loadMessages(simCards: List<SimCardInfo>, limit: Int = 350): List<SmsMessageItem> {
        val providerMessages = mutableListOf<SmsMessageItem>()
        val blocked = prefs.getBlockedSenders()
        val deletedIds = prefs.getDeletedMessageIds()
        val locallyReadIds = prefs.getReadMessageIds()

        if (hasPermission(Manifest.permission.READ_SMS)) {
            runCatching {
                appContext.contentResolver.query(
                    Telephony.Sms.CONTENT_URI,
                    null,
                    null,
                    null,
                    "${Telephony.Sms.DATE} DESC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(Telephony.Sms._ID)
                    val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                    val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                    val typeIdx = cursor.getColumnIndex(Telephony.Sms.TYPE)
                    val statusIdx = cursor.getColumnIndex(Telephony.Sms.STATUS)
                    val readIdx = cursor.getColumnIndex(Telephony.Sms.READ)
                    val subIdIdx = cursor.getColumnIndex("sub_id").let {
                        if (it >= 0) it else cursor.getColumnIndex("sim_id")
                    }

                    while (cursor.moveToNext() && providerMessages.size < limit) {
                        val rawId = if (idIdx >= 0) cursor.getLong(idIdx).toString() else UUID.randomUUID().toString()
                        val itemId = "sys_$rawId"
                        if (itemId in deletedIds) continue

                        val address = if (addrIdx >= 0) cursor.getString(addrIdx).orEmpty() else ""
                        val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
                        if (address.isBlank() && body.isBlank()) continue
                        if (AddressUtils.normalizeKey(address) in blocked) continue

                        val timestamp = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                        val type = if (typeIdx >= 0) cursor.getInt(typeIdx) else Telephony.Sms.MESSAGE_TYPE_INBOX
                        val deliveryStatus = if (statusIdx >= 0) cursor.getInt(statusIdx) else Telephony.Sms.STATUS_NONE
                        val readFlag = if (readIdx >= 0) cursor.getInt(readIdx) else 1
                        val subId = if (subIdIdx >= 0) cursor.getInt(subIdIdx) else -1

                        val direction = if (type == Telephony.Sms.MESSAGE_TYPE_INBOX) {
                            MessageDirection.INCOMING
                        } else {
                            MessageDirection.OUTGOING
                        }

                        val sendStatus = when {
                            direction == MessageDirection.INCOMING -> SendStatus.NONE
                            type == Telephony.Sms.MESSAGE_TYPE_FAILED -> SendStatus.FAILED
                            type == Telephony.Sms.MESSAGE_TYPE_OUTBOX || type == Telephony.Sms.MESSAGE_TYPE_QUEUED -> SendStatus.SENDING
                            deliveryStatus == Telephony.Sms.STATUS_COMPLETE -> SendStatus.DELIVERED
                            type == Telephony.Sms.MESSAGE_TYPE_SENT -> SendStatus.SENT
                            else -> SendStatus.NONE
                        }

                        val isUnread = direction == MessageDirection.INCOMING &&
                            readFlag == 0 &&
                            itemId !in locallyReadIds

                        val (slot, carrier) = resolveSimSlot(subId, simCards)
                        val displayName = resolveDisplayName(address)
                        val isMpesa = MpesaBalanceParser.isMpesaMessage(address, body)
                        val ranges = if (isMpesa) MpesaBalanceParser.findBalanceRanges(address, body) else emptyList()

                        providerMessages += SmsMessageItem(
                            id = itemId,
                            address = address,
                            displayName = displayName,
                            body = body,
                            timestampMillis = timestamp,
                            direction = direction,
                            simSlot = slot,
                            subscriptionId = subId,
                            carrierName = carrier,
                            sendStatus = sendStatus,
                            isUnread = isUnread,
                            isMpesaMessage = isMpesa,
                            balanceRanges = ranges
                        )
                    }
                }
            }
        }

        val transient = SmsEventBus.transientMessages.value
            .filter { item ->
                item.id !in deletedIds &&
                    AddressUtils.normalizeKey(item.address) !in blocked
            }
            .map { item ->
                val (slot, carrier) = if (item.simSlot == SimSlot.UNKNOWN) {
                    resolveSimSlot(item.subscriptionId, simCards)
                } else {
                    item.simSlot to (item.carrierName ?: simCards.firstOrNull { it.slot == item.simSlot }?.carrierName)
                }
                item.copy(
                    displayName = resolveDisplayName(item.address),
                    simSlot = slot,
                    carrierName = carrier,
                    isUnread = item.isUnread && item.id !in locallyReadIds
                )
            }

        val deduplicatedTransient = transient.filter { t ->
            providerMessages.none { p ->
                p.direction == t.direction &&
                    p.body == t.body &&
                    normalizeAddress(p.address) == normalizeAddress(t.address) &&
                    abs(p.timestampMillis - t.timestampMillis) < 20_000L
            }
        }

        return (deduplicatedTransient + providerMessages)
            .sortedByDescending { it.timestampMillis }
    }

    fun markMessagesAsRead(messages: List<SmsMessageItem>) {
        val unreadIds = messages.filter { it.isUnread }.map { it.id }
        if (unreadIds.isEmpty()) return
        prefs.markMessagesRead(unreadIds)

        if (isDefaultSmsApp()) {
            val sysIds = unreadIds.mapNotNull { id ->
                if (id.startsWith("sys_")) id.removePrefix("sys_") else null
            }
            for (rawId in sysIds) {
                runCatching {
                    val values = ContentValues().apply {
                        put(Telephony.Sms.READ, 1)
                        put(Telephony.Sms.SEEN, 1)
                    }
                    appContext.contentResolver.update(
                        Uri.withAppendedPath(Telephony.Sms.CONTENT_URI, rawId),
                        values,
                        null,
                        null
                    )
                }
            }
        }
    }

    fun deleteMessages(messages: List<SmsMessageItem>) {
        if (messages.isEmpty()) return
        val ids = messages.map { it.id }
        prefs.markMessagesDeleted(ids)

        if (isDefaultSmsApp()) {
            for (id in ids) {
                if (id.startsWith("sys_")) {
                    val rawId = id.removePrefix("sys_")
                    runCatching {
                        appContext.contentResolver.delete(
                            Uri.withAppendedPath(Telephony.Sms.CONTENT_URI, rawId),
                            null,
                            null
                        )
                    }
                }
            }
        }
    }

    fun sendSms(
        recipient: String,
        body: String,
        selectedSim: SimCardInfo?,
        preferredSlot: SimSlot
    ): Result<SmsMessageItem> {
        val cleanRecipient = recipient.trim()
        val cleanBody = body.trim()
        if (cleanRecipient.isEmpty()) {
            return Result.failure(IllegalArgumentException("Recipient is required"))
        }
        if (cleanBody.isEmpty()) {
            return Result.failure(IllegalArgumentException("Message text is empty"))
        }
        if (!hasPermission(Manifest.permission.SEND_SMS)) {
            return Result.failure(SecurityException("SEND_SMS permission not granted"))
        }

        val simCards = getActiveSimCards()
        val effectiveSim = selectedSim
            ?: simCards.firstOrNull { it.slot == preferredSlot }
            ?: simCards.firstOrNull()

        val subId = effectiveSim?.subscriptionId
            ?: SubscriptionManager.getDefaultSmsSubscriptionId()

        val smsManager = getSmsManagerForSub(subId)
            ?: return Result.failure(IllegalStateException("SMS service unavailable on this device"))

        val localId = "local_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        var insertedUri: Uri? = null

        if (isDefaultSmsApp()) {
            insertedUri = runCatching {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, cleanRecipient)
                    put(Telephony.Sms.BODY, cleanBody)
                    put(Telephony.Sms.DATE, now)
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_OUTBOX)
                    if (subId > 0) {
                        put("sub_id", subId)
                    }
                }
                appContext.contentResolver.insert(Telephony.Sms.Outbox.CONTENT_URI, values)
            }.getOrNull()
        }

        val sentIntent = Intent(ACTION_SMS_SENT).apply {
            setPackage(appContext.packageName)
            putExtra(EXTRA_LOCAL_ID, localId)
            insertedUri?.let { putExtra(EXTRA_PROVIDER_URI, it.toString()) }
        }
        val deliveredIntent = Intent(ACTION_SMS_DELIVERED).apply {
            setPackage(appContext.packageName)
            putExtra(EXTRA_LOCAL_ID, localId)
            insertedUri?.let { putExtra(EXTRA_PROVIDER_URI, it.toString()) }
        }

        val requestCodeBase = localId.hashCode()
        val sentPending = PendingIntent.getBroadcast(
            appContext,
            requestCodeBase,
            sentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val deliveredPending = PendingIntent.getBroadcast(
            appContext,
            requestCodeBase + 1,
            deliveredIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val parts = smsManager.divideMessage(cleanBody)
        if (parts.size > 1) {
            val sentList = ArrayList<PendingIntent>(parts.size).apply {
                repeat(parts.size) { add(sentPending) }
            }
            val deliveredList = ArrayList<PendingIntent>(parts.size).apply {
                repeat(parts.size) { add(deliveredPending) }
            }
            smsManager.sendMultipartTextMessage(
                cleanRecipient,
                null,
                parts,
                sentList,
                deliveredList
            )
        } else {
            smsManager.sendTextMessage(
                cleanRecipient,
                null,
                cleanBody,
                sentPending,
                deliveredPending
            )
        }

        val resolvedSlot = effectiveSim?.slot ?: preferredSlot
        val isMpesa = MpesaBalanceParser.isMpesaMessage(cleanRecipient, cleanBody)
        val item = SmsMessageItem(
            id = insertedUri?.let { "sys_${ContentUris.parseId(it)}" } ?: localId,
            address = cleanRecipient,
            displayName = resolveDisplayName(cleanRecipient),
            body = cleanBody,
            timestampMillis = now,
            direction = MessageDirection.OUTGOING,
            simSlot = resolvedSlot,
            subscriptionId = subId,
            carrierName = effectiveSim?.carrierName,
            sendStatus = SendStatus.SENDING,
            isMpesaMessage = isMpesa,
            balanceRanges = if (isMpesa) MpesaBalanceParser.findBalanceRanges(cleanRecipient, cleanBody) else emptyList()
        )

        if (insertedUri == null) {
            SmsEventBus.addTransientMessage(item)
        } else {
            SmsEventBus.notifyChanged()
        }

        return Result.success(item)
    }

    fun registerSmsObserver(onChange: () -> Unit): ContentObserver? {
        if (!hasPermission(Manifest.permission.READ_SMS)) return null
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                onChange()
            }
        }
        runCatching {
            appContext.contentResolver.registerContentObserver(
                Telephony.Sms.CONTENT_URI,
                true,
                observer
            )
        }
        return observer
    }

    fun unregisterSmsObserver(observer: ContentObserver?) {
        if (observer != null) {
            runCatching { appContext.contentResolver.unregisterContentObserver(observer) }
        }
    }

    private fun getSmsManagerForSub(subId: Int): SmsManager? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val base = appContext.getSystemService(SmsManager::class.java)
            if (base != null && subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID && subId > 0) {
                base.createForSubscriptionId(subId)
            } else {
                base
            }
        } else {
            @Suppress("DEPRECATION")
            if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID && subId > 0) {
                SmsManager.getSmsManagerForSubscriptionId(subId)
            } else {
                SmsManager.getDefault()
            }
        }
    }

    private fun resolveDisplayName(address: String): String {
        if (address.isBlank()) return "Unknown"
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) return address
        // Avoid querying Contacts for short alphanumeric sender IDs like MPESA
        if (address.any { it.isLetter() }) return address

        contactNameCache[address]?.let { return it }

        val resolved = runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(address)
            )
            appContext.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()

        val name = resolved?.takeIf { it.isNotBlank() } ?: address
        contactNameCache[address] = name
        return name
    }

    fun loadContacts(limit: Int = 500): List<ContactEntry> {
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) return emptyList()
        val results = mutableListOf<ContactEntry>()
        val seenKeys = hashSetOf<String>()

        runCatching {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone._ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            appContext.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

                while (cursor.moveToNext() && results.size < limit) {
                    val number = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                    if (number.isBlank()) continue
                    val name = if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotBlank() } ?: number
                    } else {
                        number
                    }
                    val normKey = "${name.lowercase()}|${AddressUtils.normalizeKey(number)}"
                    if (!seenKeys.add(normKey)) continue

                    val id = if (idIdx >= 0) cursor.getLong(idIdx).toString() else normKey
                    results += ContactEntry(
                        id = id,
                        name = name,
                        phoneNumber = number,
                        avatarLetter = AddressUtils.avatarLetter(name)
                    )
                }
            }
        }
        return results
    }

    fun resolveContactFromUri(contactUri: Uri): ContactEntry? {
        return runCatching {
            val contactId = appContext.contentResolver.query(
                contactUri,
                arrayOf(
                    ContactsContract.Contacts._ID,
                    ContactsContract.Contacts.DISPLAY_NAME
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getString(0)
                    val name = cursor.getString(1).orEmpty()
                    id to name
                } else {
                    null
                }
            } ?: return null

            val (id, displayName) = contactId
            appContext.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                arrayOf(id),
                null
            )?.use { phoneCursor ->
                if (phoneCursor.moveToFirst()) {
                    val number = phoneCursor.getString(0)?.trim().orEmpty()
                    if (number.isNotEmpty()) {
                        val finalName = displayName.ifBlank { number }
                        ContactEntry(
                            id = id,
                            name = finalName,
                            phoneNumber = number,
                            avatarLetter = AddressUtils.avatarLetter(finalName)
                        )
                    } else {
                        null
                    }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(appContext, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun normalizeAddress(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.any { it.isLetter() }) {
            trimmed.uppercase()
        } else {
            val digits = trimmed.filter { it.isDigit() }
            if (digits.length >= 9) digits.takeLast(9) else digits
        }
    }
}
