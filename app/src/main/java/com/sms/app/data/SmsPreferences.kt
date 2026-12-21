package com.sms.app.data

import android.content.Context
import com.sms.app.model.AddressUtils

class SmsPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("sms_app_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_BLUR_BALANCES = "blur_balances"
        private const val KEY_TEXT_SIZE_SP = "message_text_size_sp"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_FIRST_NAME = "user_first_name"
        private const val KEY_NAME_PROMPT_DISMISSED = "name_prompt_dismissed"
        private const val KEY_PINNED_THREADS = "pinned_threads"
        private const val KEY_ARCHIVED_THREADS = "archived_threads"
        private const val KEY_BLOCKED_SENDERS = "blocked_senders"
        private const val KEY_DELETED_MESSAGES = "deleted_messages"
        private const val KEY_READ_MESSAGES = "read_messages"
        private const val KEY_DELETED_MESSAGES_LIST = "deleted_messages_list"
        private const val KEY_READ_MESSAGES_LIST = "read_messages_list"
        private const val MAX_TRACKED_IDS = 500
        private const val LIST_DELIMITER = "|"

        const val MIN_TEXT_SIZE_SP = 11f
        const val MAX_TEXT_SIZE_SP = 28f
        const val DEFAULT_TEXT_SIZE_SP = 14f
    }

    fun getBlurBalances(): Boolean = prefs.getBoolean(KEY_BLUR_BALANCES, true)

    fun setBlurBalances(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLUR_BALANCES, enabled).apply()
    }

    fun getUserName(): String {
        val current = prefs.getString(KEY_USER_NAME, "")?.trim().orEmpty()
        if (current.isNotEmpty()) return current
        return prefs.getString(KEY_USER_FIRST_NAME, "")?.trim().orEmpty()
    }

    fun setUserName(name: String) {
        val singleWord = name.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
        prefs.edit()
            .putString(KEY_USER_NAME, singleWord)
            .remove(KEY_USER_FIRST_NAME)
            .putBoolean(KEY_NAME_PROMPT_DISMISSED, false)
            .apply()
    }

    fun isNamePromptDismissed(): Boolean = prefs.getBoolean(KEY_NAME_PROMPT_DISMISSED, false)

    fun setNamePromptDismissed(dismissed: Boolean) {
        prefs.edit().putBoolean(KEY_NAME_PROMPT_DISMISSED, dismissed).apply()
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

    fun getDeletedMessageIds(): Set<String> = readBoundedIds(KEY_DELETED_MESSAGES_LIST, KEY_DELETED_MESSAGES).toSet()

    fun markMessagesDeleted(ids: Collection<String>): Set<String> {
        return appendBoundedIds(KEY_DELETED_MESSAGES_LIST, KEY_DELETED_MESSAGES, ids)
    }

    fun getReadMessageIds(): Set<String> = readBoundedIds(KEY_READ_MESSAGES_LIST, KEY_READ_MESSAGES).toSet()

    fun markMessagesRead(ids: Collection<String>): Set<String> {
        if (ids.isEmpty()) return getReadMessageIds()
        return appendBoundedIds(KEY_READ_MESSAGES_LIST, KEY_READ_MESSAGES, ids)
    }

    private fun readBoundedIds(listKey: String, legacySetKey: String): LinkedHashSet<String> {
        val result = LinkedHashSet<String>()
        val encoded = prefs.getString(listKey, null)
        if (!encoded.isNullOrEmpty()) {
            encoded.split(LIST_DELIMITER).filter { it.isNotEmpty() }.forEach { result.add(it) }
        } else {
            runCatching {
                prefs.getStringSet(legacySetKey, emptySet()).orEmpty().forEach { result.add(it) }
            }
        }
        return result
    }

    private fun appendBoundedIds(
        listKey: String,
        legacySetKey: String,
        ids: Collection<String>
    ): Set<String> {
        val ordered = readBoundedIds(listKey, legacySetKey)
        for (id in ids) {
            if (id.isNotEmpty()) {
                ordered.remove(id)
                ordered.add(id)
            }
        }
        val trimmed = if (ordered.size > MAX_TRACKED_IDS) {
            ordered.toList().takeLast(MAX_TRACKED_IDS)
        } else {
            ordered.toList()
        }
        prefs.edit()
            .putString(listKey, trimmed.joinToString(LIST_DELIMITER))
            .remove(legacySetKey)
            .apply()
        return trimmed.toSet()
    }
}
