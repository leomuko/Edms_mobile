package com.edmsplus.mobile.feature.planner.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.planner.CalendarEntry
import com.edmsplus.mobile.core.domain.planner.CalendarRepository
import com.edmsplus.mobile.core.navigation.EventEdit
import com.edmsplus.mobile.core.navigation.Meetings
import com.edmsplus.mobile.core.ui.toNavKey
import com.edmsplus.mobile.feature.planner.PlannerRules
import kotlin.time.Clock
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

class CalendarViewModel(
    private val calendar: CalendarRepository,
    private val clock: Clock = Clock.System,
    zone: TimeZone = TimeZoneContext.System.currentTimeZone(),
) : ViewModel() {
    private val today = clock.now().toLocalDateTime(zone).date
    private val _state = MutableStateFlow(
        CalendarUiState(year = today.year, month = today.month.number, today = today, selected = today),
    )
    val state = _state.asStateFlow()
    private val _effects = Channel<CalendarEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()
    private var loading: Job? = null

    init {
        load()
    }

    /** Keeps what is on screen until the new month arrives, so changing month never flashes a skeleton. */
    private fun load() {
        loading?.cancel()
        val range = PlannerRules.fetchRange(_state.value.year, _state.value.month)
        loading = viewModelScope.launch {
            calendar.entries(range.start, range.endInclusive).collect { next ->
                _state.update {
                    if (next is LoadState.Loading && it.entries is LoadState.Content) it else it.copy(entries = next)
                }
            }
        }
    }

    fun onAction(action: CalendarAction) {
        when (action) {
            CalendarAction.PreviousMonth -> showMonth(monthStart().plus(-1, DateTimeUnit.MONTH))
            CalendarAction.NextMonth -> showMonth(monthStart().plus(1, DateTimeUnit.MONTH))
            CalendarAction.ThisMonth -> showMonth(today)
            is CalendarAction.SelectDate -> select(action.date)
            is CalendarAction.ToggleType -> _state.update {
                val types = if (action.type in it.types) it.types - action.type else it.types + action.type
                // With nothing selected the calendar would look empty for no visible reason.
                if (types.isEmpty()) it else it.copy(types = types)
            }
            is CalendarAction.Open -> send(CalendarEffect.Navigate(action.entry.target().toNavKey()))
            CalendarAction.AddEvent ->
                send(CalendarEffect.Navigate(EventEdit(date = _state.value.selected.toString())))
            CalendarAction.OpenMeetings -> send(CalendarEffect.Navigate(Meetings))
            CalendarAction.Retry -> {
                _state.update { it.copy(entries = LoadState.Loading) }
                load()
            }
        }
    }

    private fun monthStart() = LocalDate(_state.value.year, _state.value.month, 1)

    private fun showMonth(date: LocalDate) {
        val isThisMonth = date.year == today.year && date.month == today.month
        val selected = if (isThisMonth) today else LocalDate(date.year, date.month.number, 1)
        _state.update { it.copy(year = date.year, month = date.month.number, selected = selected) }
        load()
    }

    private fun select(date: LocalDate) {
        if (date.year == _state.value.year && date.month.number == _state.value.month) {
            _state.update { it.copy(selected = date) }
        } else {
            _state.update { it.copy(year = date.year, month = date.month.number, selected = date) }
            load()
        }
    }

    private fun send(effect: CalendarEffect) {
        _effects.trySend(effect)
    }
}

private fun CalendarEntry.target(): ItemTarget = when (this) {
    is CalendarEntry.EventEntry -> ItemTarget.Event(eventId)
    is CalendarEntry.TaskEntry -> ItemTarget.Task(taskId)
    is CalendarEntry.MeetingEntry -> ItemTarget.Meeting(meetingId)
}
