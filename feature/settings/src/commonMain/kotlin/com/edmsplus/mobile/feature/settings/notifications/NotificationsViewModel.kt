package com.edmsplus.mobile.feature.settings.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.profile.NotificationPreferences
import com.edmsplus.mobile.core.domain.profile.PreferencesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModel(private val preferences: PreferencesRepository) : ViewModel() {
    private val _state = MutableStateFlow(NotificationsUiState())
    val state = _state.asStateFlow()
    private val _effects = Channel<NotificationsEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()
    private val reload = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            reload.flatMapLatest { preferences.notificationPreferences() }.collect { result ->
                _state.update { it.copy(prefs = result) }
            }
        }
    }

    fun onAction(action: NotificationsAction) {
        when (action) {
            is NotificationsAction.SetPush -> update { it.copy(pushEnabled = action.enabled) }
            is NotificationsAction.SetCategory -> update { it.copy(categories = it.categories + (action.category to action.enabled)) }
            is NotificationsAction.SetQuietHoursEnabled -> update { it.copy(quietHours = it.quietHours.copy(enabled = action.enabled)) }
            is NotificationsAction.SetQuietStart -> setQuiet(action.time, null)
            is NotificationsAction.SetQuietEnd -> setQuiet(null, action.time)
            NotificationsAction.Retry -> {
                _state.update { it.copy(prefs = LoadState.Loading) }
                reload.update { it + 1 }
            }
        }
    }

    private fun setQuiet(start: LocalTime?, end: LocalTime?) {
        val current = (_state.value.prefs as? LoadState.Content)?.value?.quietHours ?: return
        val newStart = start ?: current.start
        val newEnd = end ?: current.end
        if (!NotificationRules.isValidQuietHours(newStart, newEnd)) {
            _effects.trySend(NotificationsEffect.QuietTimesMustDiffer)
            return
        }
        update { it.copy(quietHours = it.quietHours.copy(start = newStart, end = newEnd)) }
    }

    private fun update(change: (NotificationPreferences) -> NotificationPreferences) {
        viewModelScope.launch {
            when (val result = preferences.updateNotificationPreferences(change)) {
                is DataResult.Success -> Unit
                is DataResult.Failure -> _effects.trySend(NotificationsEffect.Failed(result.error))
            }
        }
    }
}
