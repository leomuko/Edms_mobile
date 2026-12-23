package com.edmsplus.mobile.feature.planner

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.planner.MeetingTime
import com.edmsplus.mobile.feature.planner.calendar.CalendarAction
import com.edmsplus.mobile.feature.planner.calendar.CalendarViewModel
import com.edmsplus.mobile.feature.planner.event.EventDetailAction
import com.edmsplus.mobile.feature.planner.event.EventDetailEffect
import com.edmsplus.mobile.feature.planner.event.EventDetailViewModel
import com.edmsplus.mobile.feature.planner.event.EventEditAction
import com.edmsplus.mobile.feature.planner.event.EventEditArgs
import com.edmsplus.mobile.feature.planner.event.EventEditEffect
import com.edmsplus.mobile.feature.planner.event.EventEditViewModel
import com.edmsplus.mobile.feature.planner.meetings.MeetingDetailAction
import com.edmsplus.mobile.feature.planner.meetings.MeetingDetailViewModel
import com.edmsplus.mobile.feature.planner.meetings.MeetingsAction
import com.edmsplus.mobile.feature.planner.meetings.MeetingsViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class FailurePathsTest {
    private val offline = LoadState.Failed(DataError.Offline)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun edit(calendar: FakeCalendar, id: String? = null) =
        EventEditViewModel(EventEditArgs(id, "2026-06-10"), calendar, Clock.System, TimeZone.UTC)

    @Test
    fun calendarLoadFailureCanBeRetried() {
        val calendar = FakeCalendar().apply { loadError = DataError.Offline }
        val vm = CalendarViewModel(calendar, Clock.System, TimeZone.UTC)
        assertEquals(offline, vm.state.value.entries)
        calendar.loadError = null
        vm.onAction(CalendarAction.Retry)
        assertIs<LoadState.Content<*>>(vm.state.value.entries)
    }

    @Test
    fun eventDetailLoadFailureCanBeRetried() {
        val calendar = FakeCalendar(events = listOf(event("a"))).apply { loadError = DataError.Offline }
        val vm = EventDetailViewModel("a", calendar, FakeSession())
        assertEquals(offline, vm.state.value.event)
        calendar.loadError = null
        vm.onAction(EventDetailAction.Retry)
        assertIs<LoadState.Content<*>>(vm.state.value.event)
    }

    @Test
    fun failedDeleteKeepsTheEventAndReports() = runTest {
        val calendar = FakeCalendar(events = listOf(event("a"))).apply { failNext = DataError.Offline }
        val vm = EventDetailViewModel("a", calendar, FakeSession())
        vm.effects.test {
            vm.onAction(EventDetailAction.ConfirmDelete)
            assertEquals(EventDetailEffect.Failed(DataError.Offline), awaitItem())
        }
        assertFalse(vm.state.value.deleting)
        assertIs<LoadState.Content<*>>(vm.state.value.event)
    }

    @Test
    fun deletingTwiceDeletesOnce() {
        val gate = CompletableDeferred<Unit>()
        val calendar = FakeCalendar(events = listOf(event("a"))).apply { this.gate = gate }
        val vm = EventDetailViewModel("a", calendar, FakeSession())
        vm.onAction(EventDetailAction.ConfirmDelete)
        vm.onAction(EventDetailAction.ConfirmDelete)
        gate.complete(Unit)
        assertEquals(1, calendar.deleted.size)
    }

    @Test
    fun editLoadFailureCanBeRetriedAndNothingIsSavedMeanwhile() {
        val calendar = FakeCalendar(events = listOf(event("a"))).apply { loadError = DataError.Offline }
        val vm = edit(calendar, "a")
        assertEquals(offline, vm.state.value.load)
        vm.onAction(EventEditAction.Save)
        assertFalse(vm.state.value.saving)
        calendar.loadError = null
        vm.onAction(EventEditAction.Retry)
        assertEquals("Planning", vm.state.value.form.title)
    }

    @Test
    fun failedSaveKeepsWhatWasTyped() {
        val calendar = FakeCalendar().apply { failNext = DataError.Offline }
        val vm = edit(calendar)
        vm.onAction(EventEditAction.TitleChanged("Offsite"))
        vm.onAction(EventEditAction.Save)
        assertEquals("Offsite", vm.state.value.form.title)
        assertTrue(vm.state.value.hasChanges)
    }

    @Test
    fun savingTwiceCreatesOnce() {
        val gate = CompletableDeferred<Unit>()
        val calendar = FakeCalendar().apply { this.gate = gate }
        val vm = edit(calendar)
        vm.onAction(EventEditAction.TitleChanged("Offsite"))
        vm.onAction(EventEditAction.Save)
        vm.onAction(EventEditAction.Save)
        gate.complete(Unit)
        vm.onAction(EventEditAction.Save)
        assertEquals(1, calendar.created.size)
    }

    @Test
    fun discardGuardKeepsOrClosesAsAsked() = runTest {
        val vm = edit(FakeCalendar())
        vm.effects.test {
            vm.onAction(EventEditAction.TitleChanged("Draft"))
            vm.onAction(EventEditAction.Back)
            vm.onAction(EventEditAction.KeepEditing)
            assertFalse(vm.state.value.confirmingDiscard)
            expectNoEvents()
            vm.onAction(EventEditAction.Back)
            vm.onAction(EventEditAction.ConfirmDiscard)
            assertEquals(EventEditEffect.Close, awaitItem())
        }
    }

    @Test
    fun leavingAnUntouchedFormDoesNotAsk() = runTest {
        val vm = edit(FakeCalendar())
        vm.effects.test {
            vm.onAction(EventEditAction.Back)
            assertEquals(EventEditEffect.Close, awaitItem())
        }
    }

    @Test
    fun meetingsLoadFailureCanBeRetried() {
        val meetings = FakeMeetings().apply { loadError = DataError.Offline }
        val vm = MeetingsViewModel(meetings)
        assertEquals(offline, vm.state.value.meetings)
        meetings.loadError = null
        vm.onAction(MeetingsAction.Retry)
        assertIs<LoadState.Content<*>>(vm.state.value.meetings)
        vm.onAction(MeetingsAction.SelectTime(MeetingTime.PAST))
        assertEquals(MeetingTime.PAST, vm.state.value.shownTime)
    }

    @Test
    fun meetingLoadFailureCanBeRetried() {
        val meetings = FakeMeetings().apply { loadError = DataError.Offline }
        val vm = MeetingDetailViewModel("m", meetings, FakeSession())
        assertEquals(offline, vm.state.value.meeting)
        meetings.loadError = null
        vm.onAction(MeetingDetailAction.Retry)
        assertIs<LoadState.Content<*>>(vm.state.value.meeting)
    }

    @Test
    fun acknowledgingTwiceSendsOnce() {
        val gate = CompletableDeferred<Unit>()
        val meetings = FakeMeetings().apply { this.gate = gate }
        val vm = MeetingDetailViewModel("m", meetings, FakeSession())
        vm.onAction(MeetingDetailAction.Acknowledge)
        vm.onAction(MeetingDetailAction.Acknowledge)
        gate.complete(Unit)
        assertEquals(1, meetings.acknowledged)
    }
}
