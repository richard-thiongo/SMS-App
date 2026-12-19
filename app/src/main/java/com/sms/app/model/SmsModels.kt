package com.sms.app.model

enum class SimSlot(val slotNumber: Int, val label: String) {
    SIM_1(1, "SIM 1"),
    SIM_2(2, "SIM 2"),
    UNKNOWN(0, "SIM");

    companion object {
        fun fromSlotIndex(index: Int): SimSlot = when (index) {
            0 -> SIM_1
            1 -> SIM_2
            else -> UNKNOWN
        }
    }
}

data class SimCardInfo(
    val slot: SimSlot,
    val subscriptionId: Int,
    val carrierName: String,
    val phoneNumber: String? = null
)

enum class MessageDirection {
    INCOMING,
    OUTGOING
}

enum class SendStatus {
    NONE,
    SENDING,
    SENT,
    DELIVERED,
    FAILED
}

data class SmsMessageItem(
    val id: String,
    val address: String,
    val displayName: String,
    val body: String,
    val timestampMillis: Long,
    val direction: MessageDirection,
    val simSlot: SimSlot,
    val subscriptionId: Int,
    val carrierName: String? = null,
    val sendStatus: SendStatus = SendStatus.NONE,
    val isUnread: Boolean = false,
    val isMpesaMessage: Boolean = false,
    val balanceRanges: List<IntRange> = emptyList()
)

enum class HomeTab(val label: String) {
    SIM_1("SIM 1"),
    SIM_2("SIM 2"),
    ARCHIVED("Archived")
}

data class ConversationRow(
    val threadKey: String,
    val address: String,
    val displayName: String,
    val avatarLetter: String,
    val latestMessage: SmsMessageItem,
    val messageCount: Int,
    val unreadCount: Int,
    val isPinned: Boolean,
    val isArchived: Boolean,
    val canReply: Boolean
)

data class ContactEntry(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val avatarLetter: String
)

object AddressUtils {
    fun normalizeKey(address: String): String {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.any { it.isLetter() }) {
            trimmed.uppercase()
        } else {
            val digits = trimmed.filter { it.isDigit() }
            if (digits.length >= 9) digits.takeLast(9) else digits
        }
    }

    fun isReplyable(address: String): Boolean {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.any { it.isLetter() }) return false
        return trimmed.count { it.isDigit() } >= 7
    }

    fun avatarLetter(displayName: String): String {
        val firstLetter = displayName.trim().firstOrNull { it.isLetterOrDigit() }
        return firstLetter?.uppercaseChar()?.toString() ?: "#"
    }
}
