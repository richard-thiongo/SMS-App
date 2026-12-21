package com.sms.app.ui

import android.app.Application
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sms.app.data.SmsPreferences
import com.sms.app.model.AddressUtils
import com.sms.app.model.ContactEntry
import com.sms.app.model.ConversationRow
import com.sms.app.model.HomeTab
import com.sms.app.model.SimCardInfo
import com.sms.app.model.SimSlot
import com.sms.app.model.SmsMessageItem
import com.sms.app.telephony.IncomingSmsHandler
import com.sms.app.telephony.SmsEventBus
import com.sms.app.telephony.SmsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val NEW_THREAD_KEY = "__NEW__"

data class SmsUiState(
    val isInitializing: Boolean = true,
    val allMessages: List<SmsMessageItem> = emptyList(),
    val contacts: List<ContactEntry> = emptyList(),
    val simCards: List<SimCardInfo> = emptyList(),
    val selectedHomeTab: HomeTab = HomeTab.SIM_1,
    val activeThreadKey: String? = null,
    val justOpenedUnreadIds: Set<String> = emptySet(),
    val draftRecipientName: String? = null,
    val showSettings: Boolean = false,
    val userName: String = "",
    val namePromptDismissed: Boolean = false,
    val blurBalances: Boolean = true,
    val messageTextSizeSp: Float = SmsPreferences.DEFAULT_TEXT_SIZE_SP,
    val pinnedThreads: Set<String> = emptySet(),
    val archivedThreads: Set<String> = emptySet(),
    val blockedSenders: Set<String> = emptySet(),
    val sendSimSlot: SimSlot = SimSlot.SIM_1,
    val recipientInput: String = "",
    val messageInput: String = "",
    val unblurredMessageIds: Set<String> = emptySet(),
    val hasCorePermissions: Boolean = false,
    val isDefaultSmsApp: Boolean = false,
    val statusNotice: String? = null
) {
    private val nonArchivedMessages: List<SmsMessageItem>
        get() = allMessages.filter { AddressUtils.normalizeKey(it.address) !in archivedThreads }

    val availableHomeTabs: List<HomeTab>
        get() {
            val activeSlots = simCards.map { it.slot }.toSet()
            val hasSim1Messages = nonArchivedMessages.any {
                it.simSlot == SimSlot.SIM_1 || it.simSlot == SimSlot.UNKNOWN
            }
            val hasSim2Messages = nonArchivedMessages.any {
                it.simSlot == SimSlot.SIM_2
            }
            val tabs = mutableListOf<HomeTab>()
            if (SimSlot.SIM_1 in activeSlots || hasSim1Messages || activeSlots.isEmpty()) {
                tabs += HomeTab.SIM_1
            }
            if (SimSlot.SIM_2 in activeSlots || hasSim2Messages) {
                tabs += HomeTab.SIM_2
            }
            if (tabs.isEmpty()) {
                tabs += HomeTab.SIM_1
            }
            tabs += HomeTab.ARCHIVED
            return tabs
        }

    val shouldShowSimChooser: Boolean
        get() = simCards.size > 1

    val sim1UnreadCount: Int
        get() = nonArchivedMessages.count {
            (it.simSlot == SimSlot.SIM_1 || it.simSlot == SimSlot.UNKNOWN) && it.isUnread
        }

    val sim2UnreadCount: Int
        get() = nonArchivedMessages.count {
            it.simSlot == SimSlot.SIM_2 && it.isUnread
        }

    val archivedUnreadCount: Int
        get() = allMessages.count {
            AddressUtils.normalizeKey(it.address) in archivedThreads && it.isUnread
        }

    fun rowsForTab(tab: HomeTab): List<ConversationRow> {
        val tabMessages = when (tab) {
            HomeTab.SIM_1 -> nonArchivedMessages.filter {
                it.simSlot == SimSlot.SIM_1 || it.simSlot == SimSlot.UNKNOWN
            }
            HomeTab.SIM_2 -> nonArchivedMessages.filter {
                it.simSlot == SimSlot.SIM_2
            }
            HomeTab.ARCHIVED -> allMessages.filter {
                AddressUtils.normalizeKey(it.address) in archivedThreads
            }
        }

        val grouped = linkedMapOf<String, MutableList<SmsMessageItem>>()
        for (msg in tabMessages) {
            val key = AddressUtils.normalizeKey(msg.address)
            if (key.isEmpty()) continue
            grouped.getOrPut(key) { mutableListOf() }.add(msg)
        }

        val rows = grouped.map { (key, list) ->
            val latest = list.first()
            val preferredName = list.firstOrNull { it.displayName != it.address }?.displayName
                ?: latest.displayName
            ConversationRow(
                threadKey = key,
                address = latest.address,
                displayName = preferredName,
                avatarLetter = AddressUtils.avatarLetter(preferredName),
                latestMessage = latest,
                messageCount = list.size,
                unreadCount = list.count { it.isUnread },
                isPinned = key in pinnedThreads,
                isArchived = key in archivedThreads,
                canReply = AddressUtils.isReplyable(latest.address)
            )
        }

        return if (tab == HomeTab.ARCHIVED) {
            rows.sortedByDescending { it.latestMessage.timestampMillis }
        } else {
            rows.sortedWith(
                compareByDescending<ConversationRow> { it.isPinned }
                    .thenByDescending { it.latestMessage.timestampMillis }
            )
        }
    }

    val filteredContacts: List<ContactEntry>
        get() {
            val query = recipientInput.trim()
            if (query.isEmpty()) return contacts
            val digitsQuery = query.filter { it.isDigit() }
            return contacts.filter { contact ->
                contact.name.contains(query, ignoreCase = true) ||
                    contact.phoneNumber.contains(query, ignoreCase = true) ||
                    (digitsQuery.isNotEmpty() &&
                        contact.phoneNumber.filter { it.isDigit() }.contains(digitsQuery))
            }
        }

    val isNewComposeMode: Boolean
        get() = activeThreadKey == NEW_THREAD_KEY

    val activeConversation: ConversationRow?
        get() {
            val key = activeThreadKey ?: return null
            if (key == NEW_THREAD_KEY) return null
            val matching = allMessages.filter { AddressUtils.normalizeKey(it.address) == key }
            if (matching.isEmpty()) return null
            val latest = matching.first()
            val preferredName = matching.firstOrNull { it.displayName != it.address }?.displayName
                ?: latest.displayName
            return ConversationRow(
                threadKey = key,
                address = latest.address,
                displayName = preferredName,
                avatarLetter = AddressUtils.avatarLetter(preferredName),
                latestMessage = latest,
                messageCount = matching.size,
                unreadCount = matching.count { it.isUnread },
                isPinned = key in pinnedThreads,
                isArchived = key in archivedThreads,
                canReply = AddressUtils.isReplyable(latest.address)
            )
        }

    val activeThreadMessages: List<SmsMessageItem>
        get() {
            val key = activeThreadKey ?: return emptyList()
            if (key == NEW_THREAD_KEY) return emptyList()
            val base = allMessages.filter { AddressUtils.normalizeKey(it.address) == key }
            return when (selectedHomeTab) {
                HomeTab.SIM_1 -> base.filter { it.simSlot == SimSlot.SIM_1 || it.simSlot == SimSlot.UNKNOWN }
                    .ifEmpty { base }
                HomeTab.SIM_2 -> base.filter { it.simSlot == SimSlot.SIM_2 }
                    .ifEmpty { base }
                HomeTab.ARCHIVED -> base
            }
        }
}

class SmsViewModel(application: Application) : AndroidViewModel(application) {

    val repository = SmsRepository(application)
    private val prefs = SmsPreferences(application)

    private val _uiState = MutableStateFlow(
        SmsUiState(
            userName = prefs.getUserName(),
            namePromptDismissed = prefs.isNamePromptDismissed(),
            blurBalances = prefs.getBlurBalances(),
            messageTextSizeSp = prefs.getMessageTextSizeSp(),
            pinnedThreads = prefs.getPinnedThreads(),
            archivedThreads = prefs.getArchivedThreads(),
            blockedSenders = prefs.getBlockedSenders()
        )
    )
    val uiState: StateFlow<SmsUiState> = _uiState.asStateFlow()

    private var smsObserver: ContentObserver? = null

    init {
        if (repository.hasCoreSmsPermissions()) {
            refreshAll(finishInitialization = true)
        }
        registerObserverIfNeeded()

        viewModelScope.launch {
            SmsEventBus.refreshEvents.collect {
                refreshMessagesOnly()
            }
        }
    }

    fun registerObserverIfNeeded() {
        if (smsObserver == null && repository.hasCoreSmsPermissions()) {
            smsObserver = repository.registerSmsObserver {
                refreshMessagesOnly()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        repository.unregisterSmsObserver(smsObserver)
        smsObserver = null
    }

    fun refreshAll(finishInitialization: Boolean = false) {
        registerObserverIfNeeded()
        viewModelScope.launch {
            val hasPerms = repository.hasCoreSmsPermissions()
            val isDefault = repository.isDefaultSmsApp()
            val sims = withContext(Dispatchers.IO) { repository.getActiveSimCards() }
            val messages = withContext(Dispatchers.IO) { repository.loadMessages(sims) }
            val contacts = withContext(Dispatchers.IO) { repository.loadContacts() }
            _uiState.update { state ->
                val activeSlots = sims.map { it.slot }
                val adjustedSendSlot = if (activeSlots.isNotEmpty() && state.sendSimSlot !in activeSlots) {
                    activeSlots.first()
                } else {
                    state.sendSimSlot
                }
                val activeKey = state.activeThreadKey
                val newlyOpenedUnread = if (activeKey != null && activeKey != NEW_THREAD_KEY) {
                    val unreadInOpenThread = messages.filter {
                        AddressUtils.normalizeKey(it.address) == activeKey && it.isUnread
                    }
                    if (unreadInOpenThread.isNotEmpty()) {
                        viewModelScope.launch(Dispatchers.IO) {
                            repository.markMessagesAsRead(unreadInOpenThread)
                        }
                    }
                    unreadInOpenThread.map { it.id }.toSet()
                } else {
                    emptySet()
                }
                val cleanedMessages = if (newlyOpenedUnread.isNotEmpty()) {
                    messages.map { msg ->
                        if (msg.id in newlyOpenedUnread) msg.copy(isUnread = false) else msg
                    }
                } else {
                    messages
                }
                val updatedBase = state.copy(
                    isInitializing = if (finishInitialization) false else state.isInitializing,
                    allMessages = cleanedMessages,
                    contacts = contacts,
                    simCards = sims,
                    hasCorePermissions = hasPerms,
                    isDefaultSmsApp = isDefault,
                    sendSimSlot = adjustedSendSlot,
                    justOpenedUnreadIds = state.justOpenedUnreadIds + newlyOpenedUnread,
                    pinnedThreads = prefs.getPinnedThreads(),
                    archivedThreads = prefs.getArchivedThreads(),
                    blockedSenders = prefs.getBlockedSenders()
                )
                val tabs = updatedBase.availableHomeTabs
                if (updatedBase.selectedHomeTab !in tabs) {
                    updatedBase.copy(selectedHomeTab = tabs.first())
                } else {
                    updatedBase
                }
            }
        }
    }

    fun completePermissionGate() {
        refreshAll(finishInitialization = true)
    }

    private fun refreshMessagesOnly() {
        viewModelScope.launch {
            val sims = _uiState.value.simCards.ifEmpty {
                withContext(Dispatchers.IO) { repository.getActiveSimCards() }
            }
            val messages = withContext(Dispatchers.IO) { repository.loadMessages(sims) }
            _uiState.update { state ->
                val activeKey = state.activeThreadKey
                val newlyOpenedUnread = if (activeKey != null && activeKey != NEW_THREAD_KEY) {
                    val unreadInOpenThread = messages.filter {
                        AddressUtils.normalizeKey(it.address) == activeKey && it.isUnread
                    }
                    if (unreadInOpenThread.isNotEmpty()) {
                        viewModelScope.launch(Dispatchers.IO) {
                            repository.markMessagesAsRead(unreadInOpenThread)
                        }
                    }
                    unreadInOpenThread.map { it.id }.toSet()
                } else {
                    emptySet()
                }
                val cleanedMessages = if (newlyOpenedUnread.isNotEmpty()) {
                    messages.map { msg ->
                        if (msg.id in newlyOpenedUnread) msg.copy(isUnread = false) else msg
                    }
                } else {
                    messages
                }
                state.copy(
                    allMessages = cleanedMessages,
                    simCards = sims,
                    hasCorePermissions = repository.hasCoreSmsPermissions(),
                    isDefaultSmsApp = repository.isDefaultSmsApp(),
                    justOpenedUnreadIds = state.justOpenedUnreadIds + newlyOpenedUnread,
                    pinnedThreads = prefs.getPinnedThreads(),
                    archivedThreads = prefs.getArchivedThreads(),
                    blockedSenders = prefs.getBlockedSenders()
                )
            }
        }
    }

    fun selectHomeTab(tab: HomeTab) {
        _uiState.update { state ->
            val nextSendSlot = when (tab) {
                HomeTab.SIM_1 -> SimSlot.SIM_1
                HomeTab.SIM_2 -> SimSlot.SIM_2
                HomeTab.ARCHIVED -> state.sendSimSlot
            }
            state.copy(
                selectedHomeTab = tab,
                sendSimSlot = nextSendSlot
            )
        }
    }

    fun openConversation(row: ConversationRow) {
        val threadMsgs = _uiState.value.allMessages.filter {
            AddressUtils.normalizeKey(it.address) == row.threadKey && it.isUnread
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (threadMsgs.isNotEmpty()) {
                repository.markMessagesAsRead(threadMsgs)
                refreshMessagesOnly()
            } else {
                repository.cancelNotificationForThread(row.threadKey, row.address)
            }
        }

        _uiState.update { state ->
            val lastSlot = row.latestMessage.simSlot
            val sendSlot = if (lastSlot == SimSlot.SIM_1 || lastSlot == SimSlot.SIM_2) {
                lastSlot
            } else {
                state.sendSimSlot
            }
            val updatedMessages = state.allMessages.map { msg ->
                if (AddressUtils.normalizeKey(msg.address) == row.threadKey && msg.isUnread) {
                    msg.copy(isUnread = false)
                } else {
                    msg
                }
            }
            val unreadIds = threadMsgs.map { it.id }.toSet()
            state.copy(
                allMessages = updatedMessages,
                activeThreadKey = row.threadKey,
                justOpenedUnreadIds = unreadIds,
                draftRecipientName = row.displayName,
                recipientInput = row.address,
                sendSimSlot = sendSlot
            )
        }
    }

    fun togglePinThread(row: ConversationRow) {
        togglePinThreads(listOf(row))
    }

    fun togglePinThreads(rows: List<ConversationRow>) {
        if (rows.isEmpty()) return
        val shouldPin = rows.any { !it.isPinned }
        var nextPinned = _uiState.value.pinnedThreads
        for (row in rows) {
            val currentlyPinned = row.threadKey in nextPinned
            if (shouldPin != currentlyPinned) {
                nextPinned = prefs.togglePinnedThread(row.threadKey)
            }
        }
        _uiState.update {
            it.copy(
                pinnedThreads = nextPinned,
                statusNotice = if (shouldPin) "Pinned" else "Unpinned"
            )
        }
    }

    fun toggleArchiveThread(row: ConversationRow) {
        toggleArchiveThreads(listOf(row))
    }

    fun toggleArchiveThreads(rows: List<ConversationRow>) {
        if (rows.isEmpty()) return
        val shouldArchive = rows.any { !it.isArchived }
        var nextArchived = _uiState.value.archivedThreads
        for (row in rows) {
            nextArchived = prefs.setThreadArchived(row.threadKey, shouldArchive)
        }
        _uiState.update {
            it.copy(
                archivedThreads = nextArchived,
                statusNotice = if (shouldArchive) "Archived" else "Unarchived"
            )
        }
    }

    fun markThreadsRead(rows: List<ConversationRow>) {
        if (rows.isEmpty()) return
        val keys = rows.map { it.threadKey }.toSet()
        val unreadMsgs = _uiState.value.allMessages.filter {
            AddressUtils.normalizeKey(it.address) in keys && it.isUnread
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (unreadMsgs.isNotEmpty()) {
                repository.markMessagesAsRead(unreadMsgs)
                refreshMessagesOnly()
            }
            for (row in rows) {
                repository.cancelNotificationForThread(row.threadKey, row.address)
            }
        }
        _uiState.update { state ->
            state.copy(
                allMessages = state.allMessages.map { msg ->
                    if (AddressUtils.normalizeKey(msg.address) in keys && msg.isUnread) {
                        msg.copy(isUnread = false)
                    } else {
                        msg
                    }
                },
                statusNotice = "Marked as read"
            )
        }
    }

    fun blockSpamThread(row: ConversationRow) {
        blockSpamThreads(listOf(row))
    }

    fun blockSpamThreads(rows: List<ConversationRow>) {
        if (rows.isEmpty()) return
        val keys = rows.map { it.threadKey }.toSet()
        var nextBlocked = _uiState.value.blockedSenders
        for (key in keys) {
            nextBlocked = prefs.blockSender(key)
        }
        for (row in rows) {
            repository.cancelNotificationForThread(row.threadKey, row.address)
        }
        _uiState.update { state ->
            state.copy(
                blockedSenders = nextBlocked,
                pinnedThreads = prefs.getPinnedThreads(),
                archivedThreads = prefs.getArchivedThreads(),
                allMessages = state.allMessages.filterNot {
                    AddressUtils.normalizeKey(it.address) in keys
                },
                statusNotice = if (rows.size == 1) "${rows.first().displayName} blocked" else "${rows.size} sources blocked"
            )
        }
    }

    fun unblockSender(threadKey: String) {
        val nextBlocked = prefs.unblockSender(threadKey)
        _uiState.update {
            it.copy(
                blockedSenders = nextBlocked,
                statusNotice = "Unblocked"
            )
        }
        refreshMessagesOnly()
    }

    fun deleteThread(row: ConversationRow) {
        deleteThreads(listOf(row))
    }

    fun deleteThreads(rows: List<ConversationRow>) {
        if (rows.isEmpty()) return
        val keys = rows.map { it.threadKey }.toSet()
        val matching = _uiState.value.allMessages.filter {
            AddressUtils.normalizeKey(it.address) in keys
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.deleteMessages(matching)
                for (row in rows) {
                    repository.cancelNotificationForThread(row.threadKey, row.address)
                }
            }
            _uiState.update { state ->
                state.copy(
                    allMessages = state.allMessages.filterNot {
                        AddressUtils.normalizeKey(it.address) in keys
                    },
                    statusNotice = if (rows.size == 1) "Conversation deleted" else "${rows.size} conversations deleted"
                )
            }
        }
    }

    fun deleteSingleMessage(message: SmsMessageItem) {
        deleteMessages(listOf(message))
    }

    fun deleteMessages(messages: List<SmsMessageItem>) {
        if (messages.isEmpty()) return
        val ids = messages.map { it.id }.toSet()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.deleteMessages(messages)
            }
            _uiState.update { state ->
                val remaining = state.allMessages.filterNot { it.id in ids }
                val activeKey = state.activeThreadKey
                val stillHasThreadMsgs = activeKey == null || activeKey == NEW_THREAD_KEY ||
                    remaining.any { AddressUtils.normalizeKey(it.address) == activeKey }
                state.copy(
                    allMessages = remaining,
                    activeThreadKey = if (stillHasThreadMsgs) activeKey else null,
                    statusNotice = if (messages.size == 1) "Message deleted" else "${messages.size} messages deleted"
                )
            }
        }
    }

    fun toggleMessagesBlur(messages: List<SmsMessageItem>) {
        if (messages.isEmpty()) return
        val ids = messages.map { it.id }
        _uiState.update { state ->
            val next = state.unblurredMessageIds.toMutableSet()
            val anyBlurred = ids.any { it !in next }
            if (anyBlurred) next.addAll(ids) else next.removeAll(ids.toSet())
            state.copy(unblurredMessageIds = next)
        }
    }

    fun openNewCompose() {
        _uiState.update { state ->
            state.copy(
                activeThreadKey = NEW_THREAD_KEY,
                draftRecipientName = null,
                recipientInput = "",
                messageInput = ""
            )
        }
    }

    fun selectContact(contact: ContactEntry) {
        val key = AddressUtils.normalizeKey(contact.phoneNumber)
        _uiState.update { state ->
            state.copy(
                activeThreadKey = if (key.isNotEmpty()) key else NEW_THREAD_KEY,
                draftRecipientName = contact.name,
                recipientInput = contact.phoneNumber
            )
        }
    }

    fun handlePickedContactUri(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val contact = withContext(Dispatchers.IO) { repository.resolveContactFromUri(uri) }
            if (contact != null) {
                selectContact(contact)
            } else {
                _uiState.update { it.copy(statusNotice = "No phone number on contact") }
            }
        }
    }

    fun closeThread() {
        _uiState.update { state ->
            state.copy(
                activeThreadKey = null,
                justOpenedUnreadIds = emptySet(),
                draftRecipientName = null
            )
        }
    }

    fun openSettings() {
        _uiState.update { it.copy(showSettings = true) }
    }

    fun closeSettings() {
        _uiState.update { it.copy(showSettings = false) }
    }

    fun saveUserName(rawName: String) {
        val clean = rawName.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
        if (clean.isEmpty()) return
        prefs.setUserName(clean)
        _uiState.update { it.copy(userName = clean, namePromptDismissed = false) }
    }

    fun dismissNamePrompt() {
        prefs.setNamePromptDismissed(true)
        _uiState.update { it.copy(namePromptDismissed = true) }
    }

    fun toggleBlurBalances() {
        _uiState.update { state ->
            val next = !state.blurBalances
            prefs.setBlurBalances(next)
            state.copy(
                blurBalances = next,
                unblurredMessageIds = if (next) emptySet() else state.unblurredMessageIds
            )
        }
    }

    fun toggleBalanceBlur(messageId: String) {
        _uiState.update { state ->
            val next = state.unblurredMessageIds.toMutableSet()
            if (!next.add(messageId)) {
                next.remove(messageId)
            }
            state.copy(unblurredMessageIds = next)
        }
    }

    fun setMessageTextSizeSp(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(SmsPreferences.MIN_TEXT_SIZE_SP, SmsPreferences.MAX_TEXT_SIZE_SP)
        prefs.setMessageTextSizeSp(clamped)
        _uiState.update { it.copy(messageTextSizeSp = clamped) }
    }

    fun scaleMessageTextSize(zoomFactor: Float) {
        val current = _uiState.value.messageTextSizeSp
        val next = (current * zoomFactor).coerceIn(
            SmsPreferences.MIN_TEXT_SIZE_SP,
            SmsPreferences.MAX_TEXT_SIZE_SP
        )
        prefs.setMessageTextSizeSp(next)
        _uiState.update { it.copy(messageTextSizeSp = next) }
    }

    fun setSendSimSlot(slot: SimSlot) {
        _uiState.update { it.copy(sendSimSlot = slot) }
    }

    fun updateRecipientInput(value: String) {
        _uiState.update { it.copy(recipientInput = value, draftRecipientName = null) }
    }

    fun updateMessageInput(value: String) {
        _uiState.update { it.copy(messageInput = value) }
    }

    fun clearStatusNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    fun sendCurrentMessage(chosenSlot: SimSlot? = null) {
        val snapshot = _uiState.value
        val activeRow = snapshot.activeConversation
        val recipient = (activeRow?.address ?: snapshot.recipientInput).trim()
        val body = snapshot.messageInput.trim()

        if (recipient.isEmpty()) {
            _uiState.update { it.copy(statusNotice = "Enter recipient number") }
            return
        }
        if (body.isEmpty()) {
            _uiState.update { it.copy(statusNotice = "Enter a message") }
            return
        }

        val effectiveSlot = chosenSlot ?: snapshot.sendSimSlot
        val chosenSim = snapshot.simCards.firstOrNull { it.slot == effectiveSlot }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.sendSms(
                    recipient = recipient,
                    body = body,
                    selectedSim = chosenSim,
                    preferredSlot = effectiveSlot
                )
            }
            val normalized = AddressUtils.normalizeKey(recipient)
            result.fold(
                onSuccess = {
                    if (normalized.isNotEmpty() && normalized in snapshot.archivedThreads) {
                        prefs.setThreadArchived(normalized, false)
                    }
                    _uiState.update {
                        it.copy(
                            sendSimSlot = effectiveSlot,
                            activeThreadKey = if (normalized.isNotEmpty()) normalized else it.activeThreadKey,
                            recipientInput = recipient,
                            messageInput = ""
                        )
                    }
                    refreshMessagesOnly()
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            sendSimSlot = effectiveSlot,
                            activeThreadKey = if (normalized.isNotEmpty()) normalized else it.activeThreadKey,
                            recipientInput = recipient,
                            messageInput = ""
                        )
                    }
                    refreshMessagesOnly()
                }
            )
        }
    }

    fun resendFailedMessage(failedMessage: SmsMessageItem, chosenSlot: SimSlot) {
        val snapshot = _uiState.value
        val chosenSim = snapshot.simCards.firstOrNull { it.slot == chosenSlot }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.resendSms(
                    failedMessage = failedMessage,
                    selectedSim = chosenSim,
                    preferredSlot = chosenSlot
                )
            }
            result.fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(
                            sendSimSlot = chosenSlot,
                            allMessages = state.allMessages.filterNot { it.id == failedMessage.id }
                        )
                    }
                    refreshMessagesOnly()
                },
                onFailure = {
                    _uiState.update { state ->
                        state.copy(
                            sendSimSlot = chosenSlot,
                            allMessages = state.allMessages.filterNot { it.id == failedMessage.id }
                        )
                    }
                    refreshMessagesOnly()
                }
            )
        }
    }

    fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        // Handle tap on SMS notification -> redirect straight to the message thread
        val openAddress = intent.getStringExtra(IncomingSmsHandler.EXTRA_OPEN_ADDRESS)?.trim()
        if (!openAddress.isNullOrEmpty()) {
            val slotNum = intent.getIntExtra(IncomingSmsHandler.EXTRA_OPEN_SIM_SLOT, 0)
            val slot = when (slotNum) {
                1 -> SimSlot.SIM_1
                2 -> SimSlot.SIM_2
                else -> SimSlot.UNKNOWN
            }
            openThreadByAddress(openAddress, slot)
            intent.removeExtra(IncomingSmsHandler.EXTRA_OPEN_ADDRESS)
            return
        }

        val action = intent.action ?: return
        if (action == Intent.ACTION_SEND || action == Intent.ACTION_SENDTO) {
            val recipient = intent.data?.schemeSpecificPart?.substringBefore('?')?.trim().orEmpty()
            val body = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
            if (recipient.isNotEmpty() || body.isNotEmpty()) {
                val key = AddressUtils.normalizeKey(recipient).ifEmpty { NEW_THREAD_KEY }
                _uiState.update { state ->
                    state.copy(
                        showSettings = false,
                        activeThreadKey = key,
                        recipientInput = if (recipient.isNotEmpty()) recipient else state.recipientInput,
                        messageInput = if (body.isNotEmpty()) body else state.messageInput
                    )
                }
            }
        }
    }

    fun openThreadByAddress(address: String, simSlot: SimSlot = SimSlot.UNKNOWN) {
        val threadKey = AddressUtils.normalizeKey(address).ifEmpty { NEW_THREAD_KEY }
        val currentState = _uiState.value
        val matchingUnread = currentState.allMessages.filter {
            AddressUtils.normalizeKey(it.address) == threadKey && it.isUnread
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (matchingUnread.isNotEmpty()) {
                repository.markMessagesAsRead(matchingUnread)
                refreshMessagesOnly()
            } else {
                repository.cancelNotificationForThread(threadKey, address)
            }
        }

        val matchingContact = currentState.contacts.firstOrNull {
            AddressUtils.normalizeKey(it.phoneNumber) == threadKey
        }
        val matchingExisting = currentState.allMessages.firstOrNull {
            AddressUtils.normalizeKey(it.address) == threadKey
        }
        val resolvedName = matchingExisting?.displayName
            ?: matchingContact?.name
            ?: address

        val resolvedTab = when {
            threadKey in currentState.archivedThreads -> HomeTab.ARCHIVED
            simSlot == SimSlot.SIM_2 -> HomeTab.SIM_2
            simSlot == SimSlot.SIM_1 -> HomeTab.SIM_1
            matchingExisting?.simSlot == SimSlot.SIM_2 -> HomeTab.SIM_2
            else -> currentState.selectedHomeTab
        }

        val resolvedSendSlot = when {
            simSlot == SimSlot.SIM_1 || simSlot == SimSlot.SIM_2 -> simSlot
            matchingExisting?.simSlot == SimSlot.SIM_1 || matchingExisting?.simSlot == SimSlot.SIM_2 -> matchingExisting.simSlot
            else -> currentState.sendSimSlot
        }

        val unreadIds = matchingUnread.map { it.id }.toSet()
        _uiState.update { state ->
            state.copy(
                showSettings = false,
                selectedHomeTab = resolvedTab,
                activeThreadKey = threadKey,
                justOpenedUnreadIds = state.justOpenedUnreadIds + unreadIds,
                draftRecipientName = resolvedName,
                recipientInput = address,
                sendSimSlot = resolvedSendSlot,
                allMessages = state.allMessages.map { msg ->
                    if (AddressUtils.normalizeKey(msg.address) == threadKey && msg.isUnread) {
                        msg.copy(isUnread = false)
                    } else {
                        msg
                    }
                }
            )
        }
    }
}
