package com.edmsplus.mobile.feature.planner

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.feature.planner.event.EndError
import com.edmsplus.mobile.feature.planner.event.EventDetailAction
import com.edmsplus.mobile.feature.planner.event.EventDetailViewModel
import com.edmsplus.mobile.feature.planner.event.EventEditAction
import com.edmsplus.mobile.feature.planner.event.EventEditArgs
import com.edmsplus.mobile.feature.planner.event.EventEditEffect
import com.edmsplus.mobile.feature.planner.event.EventEditViewModel
import com.edmsplus.mobile.feature.planner.event.EventForm
import com.edmsplus.mobile.feature.planner.event.EventFormRules
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class EventTest {
    private val calendar = FakeCalendar(events = listOf(event("a")))

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun edit(args: EventEditArgs = EventEditArgs(null, "2026-06-10")) =
        EventEditViewModel(args, calendar, Clock.System, TimeZone.UTC)

    @Test
    fun timedEventMustEndAfterItStarts() {
        val start = instant("2026-06-10T09:00:00Z")
        assertEquals(EndError.BeforeStart, EventFormRules.validate(EventForm("x", startAt = start, endAt = start)).end)
        assertEquals(EndError.Required, EventFormRules.validate(EventForm("x", startAt = start)).end)
        assertFalse(EventFormRules.validate(EventForm("x", startAt = start, endAt = start, allDay = true)).any)
    }

    @Test
    fun savingWithoutATitleSavesNothingAndClearsTheErrorOnceTyped() {
        val vm = edit()
        vm.onAction(EventEditAction.Save)
        assertTrue(vm.state.value.errors.titleMissing)
        assertTrue(calendar.created.isEmpty())
        vm.onAction(EventEditAction.TitleChanged("Planning"))
        assertFalse(vm.state.value.errors.titleMissing)
    }

    @Test
    fun allDayEventIsStoredToTheMidnightAfterItsLastDay() = runTest {
        val vm = edit()
        vm.onAction(EventEditAction.TitleChanged("Offsite"))
        vm.onAction(EventEditAction.AllDayChanged(true))
        vm.effects.test {
            vm.onAction(EventEditAction.Save)
            assertEquals(EventEditEffect.Saved(created = true), awaitItem())
        }
        val draft = calendar.created.single()
        assertEquals(instant("2026-06-10T00:00:00Z"), draft.startAt)
        assertEquals(instant("2026-06-11T00:00:00Z"), draft.endAt)
    }

    @Test
    fun backWithChangesAsksBeforeDiscarding() {
        val vm = edit()
        vm.onAction(EventEditAction.TitleChanged("Draft"))
        vm.onAction(EventEditAction.Back)
        assertTrue(vm.state.value.confirmingDiscard)
    }

    @Test
    fun failedSaveIsReportedAndCanBeRetried() = runTest {
        val vm = edit()
        vm.onAction(EventEditAction.TitleChanged("Offsite"))
        calendar.failNext = DataError.Offline
        vm.effects.test {
            vm.onAction(EventEditAction.Save)
            assertEquals(EventEditEffect.Failed(DataError.Offline), awaitItem())
        }
        assertFalse(vm.state.value.saving)
    }

    @Test
    fun deletingAsksFirstAndOnlyOrganisersMayEdit() {
        val vm = EventDetailViewModel("a", calendar, FakeSession())
        assertTrue(vm.state.value.canEdit)
        vm.onAction(EventDetailAction.AskDelete)
        assertTrue(calendar.deleted.isEmpty())
        vm.onAction(EventDetailAction.ConfirmDelete)
        assertEquals("a", calendar.deleted.single().value)
        assertFalse(EventDetailViewModel("a", FakeCalendar(events = listOf(event("a"))), FakeSession(Colleague)).state.value.canEdit)
    }
}
