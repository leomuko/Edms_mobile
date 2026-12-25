package com.edmsplus.mobile.feature.planner

import com.edmsplus.mobile.core.domain.planner.CalendarEntryType
import com.edmsplus.mobile.feature.planner.calendar.CalendarAction
import com.edmsplus.mobile.feature.planner.calendar.CalendarViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelTest {
    private val calendar = FakeCalendar(listOf(eventEntry("a", "2026-06-10T09:00:00Z", "2026-06-10T10:00:00Z")))
    private val clock = object : Clock {
        override fun now(): Instant = instant("2026-06-10T08:00:00Z")
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = CalendarViewModel(calendar, clock, TimeZone.UTC)

    @Test
    fun changingMonthLoadsItsRangeAndSelectsItsFirstDay() {
        val vm = viewModel()
        vm.onAction(CalendarAction.NextMonth)
        assertEquals(LocalDate(2026, 7, 1), vm.state.value.selected)
        assertEquals(PlannerRules.fetchRange(2026, 7).start, calendar.ranges.last().first)
        vm.onAction(CalendarAction.ThisMonth)
        assertEquals(LocalDate(2026, 6, 10), vm.state.value.selected)
    }

    @Test
    fun filtersHideTypesButTheLastOneStaysOn() {
        val vm = viewModel()
        vm.onAction(CalendarAction.ToggleType(CalendarEntryType.EVENT))
        assertEquals(0, vm.state.value.visibleEntries.size)
        vm.onAction(CalendarAction.ToggleType(CalendarEntryType.TASK))
        vm.onAction(CalendarAction.ToggleType(CalendarEntryType.MEETING))
        assertEquals(setOf(CalendarEntryType.MEETING), vm.state.value.types)
    }
}
