package com.edmsplus.mobile.feature.planner.event

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.EventId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.planner.CalendarEvent
import com.edmsplus.mobile.core.domain.planner.CalendarRepository
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EventDetailUiState(
    val event: LoadState<CalendarEvent> = LoadState.Loading,
    val me: UserNo? = null,
    val confirmingDelete: Boolean = false,
    val deleting: Boolean = false,
) {
    /** Only the organiser may change or delete an event. */
    val canEdit: Boolean
        get() = (event as? LoadState.Content)?.value?.organizer?.userNo == me && me != null
}

sealed interface EventDetailAction {
    data object Edit : EventDetailAction
    data object AskDelete : EventDetailAction
    data object ConfirmDelete : EventDetailAction
    data object CancelDelete : EventDetailAction
    data object Retry : EventDetailAction
}

sealed interface EventDetailEffect {
    data class Edit(val eventId: String) : EventDetailEffect
    data object Deleted : EventDetailEffect
    data class Failed(val error: DataError) : EventDetailEffect
}

class EventDetailViewModel(
    private val eventId: String,
    private val calendar: CalendarRepository,
    session: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(EventDetailUiState())
    val state = _state.asStateFlow()
    private val _effects = Channel<EventDetailEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()
    private var loading: Job? = null

    init {
        viewModelScope.launch {
            session.session.collect { s ->
                _state.update { it.copy(me = (s as? Session.Active)?.user?.userNo) }
            }
        }
        load()
    }

    private fun load() {
        loading?.cancel()
        loading = viewModelScope.launch {
            calendar.event(EventId(eventId)).collect { event ->
                // Our own delete makes the event "not found"; keep showing it until the screen closes.
                _state.update { if (it.deleting) it else it.copy(event = event) }
            }
        }
    }

    fun onAction(action: EventDetailAction) {
        when (action) {
            EventDetailAction.Edit -> _effects.trySend(EventDetailEffect.Edit(eventId))
            EventDetailAction.AskDelete -> _state.update { it.copy(confirmingDelete = true) }
            EventDetailAction.CancelDelete -> _state.update { it.copy(confirmingDelete = false) }
            EventDetailAction.ConfirmDelete -> delete()
            EventDetailAction.Retry -> {
                _state.update { it.copy(event = LoadState.Loading) }
                load()
            }
        }
    }

    private fun delete() {
        if (_state.value.deleting) return
        _state.update { it.copy(confirmingDelete = false, deleting = true) }
        viewModelScope.launch {
            when (val result = calendar.deleteEvent(EventId(eventId))) {
                is DataResult.Success -> _effects.send(EventDetailEffect.Deleted)
                is DataResult.Failure -> {
                    _state.update { it.copy(deleting = false) }
                    _effects.send(EventDetailEffect.Failed(result.error))
                }
            }
        }
    }
}
