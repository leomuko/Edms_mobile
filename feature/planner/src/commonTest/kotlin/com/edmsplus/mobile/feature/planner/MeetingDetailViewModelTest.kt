package com.edmsplus.mobile.feature.planner

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.domain.MeetingActionId
import com.edmsplus.mobile.core.domain.planner.Attendance
import com.edmsplus.mobile.core.domain.planner.MinutesStatus
import com.edmsplus.mobile.feature.planner.meetings.MeetingDetailAction
import com.edmsplus.mobile.feature.planner.meetings.MeetingDetailEffect
import com.edmsplus.mobile.feature.planner.meetings.MeetingDetailViewModel
import com.edmsplus.mobile.feature.planner.meetings.MeetingMessage
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class MeetingDetailViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(meetings: FakeMeetings) = MeetingDetailViewModel("m", meetings, FakeSession())

    @Test
    fun attendanceIsSavedAndConfirmed() = runTest {
        val meetings = FakeMeetings()
        val vm = viewModel(meetings)
        vm.effects.test {
            vm.onAction(MeetingDetailAction.SetAttendance(Attendance.MAYBE))
            assertEquals(MeetingDetailEffect.Message(MeetingMessage.AttendanceSaved), awaitItem())
        }
        assertEquals(listOf(Attendance.MAYBE), meetings.attendanceSet)
    }

    @Test
    fun attendanceIsLockedWhileMinutesAreInReview() {
        val meetings = FakeMeetings(meeting(status = MinutesStatus.IN_REVIEW))
        viewModel(meetings).onAction(MeetingDetailAction.SetAttendance(Attendance.GOING))
        assertTrue(meetings.attendanceSet.isEmpty())
    }

    @Test
    fun onlyTheOwnersActionsCanBeCompleted() {
        val theirs = FakeMeetings(meeting(owner = Colleague))
        viewModel(theirs).onAction(MeetingDetailAction.SetActionDone(MeetingActionId("a"), true))
        assertTrue(theirs.doneSet.isEmpty())
        val mine = FakeMeetings()
        viewModel(mine).onAction(MeetingDetailAction.SetActionDone(MeetingActionId("a"), true))
        assertEquals(listOf(true), mine.doneSet)
    }

    @Test
    fun acknowledgingOnlyAppliesToPublishedMinutesThatRequireIt() {
        val draft = FakeMeetings(meeting(status = MinutesStatus.DRAFT))
        viewModel(draft).onAction(MeetingDetailAction.Acknowledge)
        assertEquals(0, draft.acknowledged)
        val published = FakeMeetings()
        viewModel(published).onAction(MeetingDetailAction.Acknowledge)
        assertEquals(1, published.acknowledged)
    }

    @Test
    fun failureIsReported() = runTest {
        val meetings = FakeMeetings().apply { failNext = DataError.Offline }
        val vm = viewModel(meetings)
        vm.effects.test {
            vm.onAction(MeetingDetailAction.Acknowledge)
            assertEquals(MeetingDetailEffect.Failed(DataError.Offline), awaitItem())
        }
    }
}
