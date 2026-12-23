package com.edmsplus.mobile.feature.planner.event

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.EventId
import com.edmsplus.mobile.core.domain.planner.CalendarRepository
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

/** Plain data so Koin can pass it as one parameter. [date] is ISO (yyyy-MM-dd). */
data class EventEditArgs(val eventId: String?, val date: String?)

data class EventEditUiState(
    val isEdit: Boolean = false,
    val load: LoadState<Unit> = LoadState.Loading,
    val form: EventForm = EventForm(),
    val initial: EventForm = EventForm(),
    val errors: EventFormErrors = EventFormErrors(),
    val showErrors: Boolean = false,
    val saving: Boolean = false,
    val googleConnected: Boolean = false,
    val confirmingDiscard: Boolean = false,
) {
    val hasChanges: Boolean get() = form != initial
}

sealed interface EventEditAction {
    data class TitleChanged(val value: String) : EventEditAction
    data class DescriptionChanged(val value: String) : EventEditAction
    data class LocationChanged(val value: String) : EventEditAction
    data class StartChanged(val value: Instant?) : EventEditAction
    data class EndChanged(val value: Instant?) : EventEditAction
    data class AllDayChanged(val value: Boolean) : EventEditAction
    data object Save : EventEditAction
    data object Back : EventEditAction
    data object ConfirmDiscard : EventEditAction
    data object KeepEditing : EventEditAction
    data object Retry : EventEditAction
}

sealed interface EventEditEffect {
    /** Left without saving. */
    data object Close : EventEditEffect
    data class Saved(val created: Boolean) : EventEditEffect
    data class Failed(val error: DataError) : EventEditEffect
}

class EventEditViewModel(
    private val args: EventEditArgs,
    private val calendar: CalendarRepository,
    private val clock: Clock = Clock.System,
    private val zone: TimeZone = TimeZoneContext.System.currentTimeZone(),
) : ViewModel() {
    private val _state = MutableStateFlow(EventEditUiState(isEdit = args.eventId != null))
    val state = _state.asStateFlow()
    private val _effects = Channel<EventEditEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            calendar.googleSync().collect { sync ->
                if (sync is LoadState.Content) _state.update { it.copy(googleConnected = sync.value.connected) }
            }
        }
        load()
    }

    private fun load() {
        val id = args.eventId
        if (id == null) {
            val date = args.date?.let(LocalDate.Formats.ISO::parseOrNull) ?: clock.now().toLocalDateTime(zone).date
            seed(EventFormRules.newOn(date, zone))
            return
        }
        _state.update { it.copy(load = LoadState.Loading) }
        viewModelScope.launch {
            when (val result = calendar.event(EventId(id)).first { it !is LoadState.Loading }) {
                is LoadState.Content -> seed(EventFormRules.fromEvent(result.value, zone))
                is LoadState.Failed -> _state.update { it.copy(load = result) }
                LoadState.Loading -> Unit
            }
        }
    }

    /** Sets the form and the baseline "unsaved changes" is measured against. */
    private fun seed(form: EventForm) =
        _state.update { it.copy(form = form, initial = form, load = LoadState.Content(Unit)) }

    fun onAction(action: EventEditAction) {
        when (action) {
            is EventEditAction.TitleChanged -> edit { it.copy(title = action.value) }
            is EventEditAction.DescriptionChanged -> edit { it.copy(description = action.value) }
            is EventEditAction.LocationChanged -> edit { it.copy(location = action.value) }
            is EventEditAction.StartChanged -> edit {
                val end = it.endAt ?: action.value?.let { start -> if (it.allDay) start else start + 1.hours }
                it.copy(startAt = action.value, endAt = end)
            }
            is EventEditAction.EndChanged -> edit { it.copy(endAt = action.value) }
            is EventEditAction.AllDayChanged -> edit { EventFormRules.withAllDay(it, action.value, zone) }
            EventEditAction.Save -> save()
            EventEditAction.Back -> when {
                _state.value.saving -> Unit
                _state.value.hasChanges -> _state.update { it.copy(confirmingDiscard = true) }
                else -> send(EventEditEffect.Close)
            }
            EventEditAction.ConfirmDiscard -> {
                _state.update { it.copy(confirmingDiscard = false) }
                send(EventEditEffect.Close)
            }
            EventEditAction.KeepEditing -> _state.update { it.copy(confirmingDiscard = false) }
            EventEditAction.Retry -> load()
        }
    }

    /** Validates live once an error has been shown, so the message clears as soon as the field is fixed. */
    private fun edit(change: (EventForm) -> EventForm) = _state.update {
        val form = change(it.form)
        it.copy(form = form, errors = if (it.showErrors) EventFormRules.validate(form) else it.errors)
    }

    private fun save() {
        val current = _state.value
        if (current.saving || current.load !is LoadState.Content) return
        val errors = EventFormRules.validate(current.form)
        if (errors.any) {
            _state.update { it.copy(errors = errors, showErrors = true) }
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val draft = EventFormRules.toDraft(current.form, zone)
            val id = args.eventId
            val result = if (id == null) calendar.createEvent(draft) else calendar.updateEvent(EventId(id), draft)
            when (result) {
                is DataResult.Success -> {
                    // Stays "saving" until the screen closes, so a second tap cannot save twice.
                    _state.update { it.copy(initial = it.form) }
                    send(EventEditEffect.Saved(created = id == null))
                }
                is DataResult.Failure -> {
                    _state.update { it.copy(saving = false) }
                    onSaveFailed(result.error)
                }
            }
        }
    }

    private fun onSaveFailed(error: DataError) {
        if (error is DataError.Validation) {
            _state.update {
                it.copy(
                    showErrors = true,
                    errors = EventFormErrors(
                        titleMissing = "title" in error.fields,
                        startMissing = "startAt" in error.fields,
                        end = if ("endAt" in error.fields) EndError.BeforeStart else null,
                    ),
                )
            }
        } else {
            send(EventEditEffect.Failed(error))
        }
    }

    private fun send(effect: EventEditEffect) {
        _effects.trySend(effect)
    }
}
