package com.edmsplus.mobile.feature.home.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.domain.notifications.Notification
import com.edmsplus.mobile.core.domain.notifications.NotificationRepository
import com.edmsplus.mobile.core.ui.toNavKey
import com.edmsplus.mobile.feature.home.common.replacedBy
import kotlin.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext

@OptIn(ExperimentalCoroutinesApi::class)
internal class NotificationsViewModel(
    private val repository: NotificationRepository,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZoneContext.System.currentTimeZone() },
) : ViewModel() {
    private val _state = MutableStateFlow(NotificationsUiState(now = clock.now(), zone = timeZone()))
    val state: StateFlow<NotificationsUiState> = _state.asStateFlow()

    private val _effects = Channel<NotificationsEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val retryKey = MutableStateFlow(0)

    init {
        retryKey.flatMapLatest { repository.notifications() }
            .onEach { loaded ->
                _state.update { it.copy(notifications = it.notifications.replacedBy(loaded), now = clock.now(), zone = timeZone()) }
            }
            .launchIn(viewModelScope)
    }

    fun onAction(action: NotificationsAction) {
        when (action) {
            is NotificationsAction.SelectTab -> _state.update { it.copy(tab = action.tab) }
            is NotificationsAction.Open -> open(action.notification)
            is NotificationsAction.ToggleRead -> toggleRead(action.notification)
            NotificationsAction.MarkAllRead -> markAllRead()
            NotificationsAction.Retry -> retryKey.update { it + 1 }
            NotificationsAction.Back -> _effects.trySend(NotificationsEffect.Back)
        }
    }

    /** Tapping marks the item read, then opens what it points to. A failed mark does not block opening. */
    private fun open(notification: Notification) {
        viewModelScope.launch {
            if (!notification.read) repository.markRead(notification.id)
            notification.target?.let { _effects.send(NotificationsEffect.Open(it.toNavKey())) }
        }
    }

    private fun toggleRead(notification: Notification) {
        viewModelScope.launch {
            val result = if (notification.read) repository.markUnread(notification.id) else repository.markRead(notification.id)
            if (result is DataResult.Failure) _effects.send(NotificationsEffect.Failed(result.error))
        }
    }

    private fun markAllRead() {
        if (_state.value.unreadCount == 0) return
        viewModelScope.launch {
            when (val result = repository.markAllRead()) {
                is DataResult.Success -> _effects.send(NotificationsEffect.AllMarkedRead)
                is DataResult.Failure -> _effects.send(NotificationsEffect.Failed(result.error))
            }
        }
    }
}
