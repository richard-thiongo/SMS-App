package com.sms.app.telephony

import com.sms.app.model.SendStatus
import com.sms.app.model.SmsMessageItem
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Coordinates live SMS updates between BroadcastReceivers, ContentObserver, and the UI.
 * Also stores transient local messages when the app is not yet the system Default SMS app.
 */
object SmsEventBus {

    private val _refreshEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 32)
    val refreshEvents: SharedFlow<Unit> = _refreshEvents.asSharedFlow()

    private val _transientMessages = MutableStateFlow<List<SmsMessageItem>>(emptyList())
    val transientMessages: StateFlow<List<SmsMessageItem>> = _transientMessages.asStateFlow()

    fun notifyChanged() {
        _refreshEvents.tryEmit(Unit)
    }

    fun addTransientMessage(message: SmsMessageItem) {
        _transientMessages.update { current ->
            val filtered = current.filterNot { it.id == message.id }
            (listOf(message) + filtered).take(50)
        }
        notifyChanged()
    }

    fun updateTransientStatus(messageId: String, status: SendStatus) {
        _transientMessages.update { current ->
            current.map { item ->
                if (item.id == messageId) item.copy(sendStatus = status) else item
            }
        }
        notifyChanged()
    }

    fun removeTransientMessage(messageId: String) {
        _transientMessages.update { current ->
            current.filterNot { it.id == messageId }
        }
        notifyChanged()
    }
}
