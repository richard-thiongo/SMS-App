package com.sms.app.data

import android.content.Context
import com.sms.app.model.AddressUtils

class SmsPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("sms_app_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_BLUR_BALANCES = "blur_balances"
        private const val KEY_TEXT_SIZE_SP = "message_text_size_sp"
        private const val KEY_PINNED_THREADS = "pinned_threads"
        private const val KEY_ARCHIVED_THREADS = "archived_threads"
        private const val KEY_BLOCKED_SENDERS = "blocked_senders"
        private const val KEY_DELETED_MESSAGES = "deleted_messages"
        private const val KEY_READ_MESSAGES = "read_messages"

        const val MIN_TEXT_SIZE_SP = 11f
        const val MAX_TEXT_SIZE_SP = 28f
        const val DEFAULT_TEXT_SIZE_SP = 14f
    }

    fun getBlurBalances(): Boolean = prefs.getBoolean(KEY_BLUR_BALANCES, true)

    fun setBlurBalances(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLUR_BALANCES, enabled).apply()
    }

    fun getMessageTextSizeSp(): Float =
        prefs.getFloat(KEY_TEXT_SIZE_SP, DEFAULT_TEXT_SIZE_SP)
            .coerceIn(MIN_TEXT_SIZE_SP, MAX_TEXT_SIZE_SP)

    fun setMessageTextSizeSp(sizeSp: Float) {
        prefs.edit()
            .putFloat(KEY_TEXT_SIZE_SP, sizeSp.coerceIn(MIN_TEXT_SIZE_SP, MAX_TEXT_SIZE_SP))
            .apply()
    }

    fun getPinnedThreads(): Set<String> = prefs.getStringSet(KEY_PINNED_THREADS, emptySet()).orEmpty().toSet()

    fun togglePinnedThread(threadKey: String): Set<String> {
        val next = getPinnedThreads().toMutableSet()
        if (!next.add(threadKey)) next.remove(threadKey)
        prefs.edit().putStringSet(KEY_PINNED_THREADS, next).apply()
        return next
    }

    fun getArchivedThreads(): Set<String> = prefs.getStringSet(KEY_ARCHIVED_THREADS, emptySet()).orEmpty().toSet()

    fun setThreadArchived(threadKey: String, archived: Boolean): Set<String> {
        val next = getArchivedThreads().toMutableSet()
        if (archived) next.add(threadKey) else next.remove(threadKey)
        prefs.edit().putStringSet(KEY_ARCHIVED_THREADS, next).apply()
        return next
    }

    fun getBlockedSenders(): Set<String> = prefs.getStringSet(KEY_BLOCKED_SENDERS, emptySet()).orEmpty().toSet()

    fun isSenderBlocked(address: String): Boolean {
        val key = AddressUtils.normalizeKey(address)
        return key.isNotEmpty() && key in getBlockedSenders()
    }

    fun blockSender(threadKey: String): Set<String> {
        val next = getBlockedSenders().toMutableSet().apply { add(threadKey) }
        prefs.edit().putStringSet(KEY_BLOCKED_SENDERS, next).apply()
        // Also remove from pinned/archived
        val pinned = getPinnedThreads().toMutableSet().apply { remove(threadKey) }
        val archived = getArchivedThreads().toMutableSet().apply { remove(threadKey) }
        prefs.edit()
            .putStringSet(KEY_PINNED_THREADS, pinned)
            .putStringSet(KEY_ARCHIVED_THREADS, archived)
            .apply()
        return next
    }

    fun unblockSender(threadKey: String): Set<String> {
        val next = getBlockedSenders().toMutableSet().apply { remove(threadKey) }
        prefs.edit().putStringSet(KEY_BLOCKED_SENDERS, next).apply()
        return next
    }

    fun getDeletedMessageIds(): Set<String> = prefs.getStringSet(KEY_DELETED_MESSAGES, emptySet()).orEmpty().toSet()

    fun markMessagesDeleted(ids: Collection<String>): Set<String> {
        val next = getDeletedMessageIds().toMutableSet().apply { addAll(ids) }
        prefs.edit().putStringSet(KEY_DELETED_MESSAGES, next).apply()
        return next
    }

    fun getReadMessageIds(): Set<String> = prefs.getStringSet(KEY_READ_MESSAGES, emptySet()).orEmpty().toSet()

    fun markMessagesRead(ids: Collection<String>): Set<String> {
        if (ids.isEmpty()) return getReadMessageIds()
        val next = getReadMessageIds().toMutableSet().apply { addAll(ids) }
        prefs.edit().putStringSet(KEY_READ_MESSAGES, next).apply()
        return next
    }
}
