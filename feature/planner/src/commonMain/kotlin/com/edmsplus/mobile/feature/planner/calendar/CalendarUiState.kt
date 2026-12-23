package com.edmsplus.mobile.feature.planner.calendar

import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.planner.CalendarEntry
import com.edmsplus.mobile.core.domain.planner.CalendarEntryType
import com.edmsplus.mobile.core.navigation.EdmsKey
import kotlinx.datetime.LocalDate

data class CalendarUiState(
    val year: Int,
    /** 1..12 */
    val month: Int,
    val today: LocalDate,
    val selected: LocalDate,
    val types: Set<CalendarEntryType> = CalendarEntryType.entries.toSet(),
    /** Everything around the month, of every type; [types] is applied when showing. */
    val entries: LoadState<List<CalendarEntry>> = LoadState.Loading,
) {
    val visibleEntries: List<CalendarEntry>
        get() = (entries as? LoadState.Content)?.value?.filter { it.type in types }.orEmpty()
}

sealed interface CalendarAction {
    data object PreviousMonth : CalendarAction
    data object NextMonth : CalendarAction
    data object ThisMonth : CalendarAction
    data class SelectDate(val date: LocalDate) : CalendarAction
    data class ToggleType(val type: CalendarEntryType) : CalendarAction
    data class Open(val entry: CalendarEntry) : CalendarAction
    data object AddEvent : CalendarAction
    data object OpenMeetings : CalendarAction
    data object Retry : CalendarAction
}

sealed interface CalendarEffect {
    data class Navigate(val key: EdmsKey) : CalendarEffect
}
