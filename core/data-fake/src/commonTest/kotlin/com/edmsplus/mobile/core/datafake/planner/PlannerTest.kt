package com.edmsplus.mobile.core.datafake.planner

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.Scenario
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.error
import com.edmsplus.mobile.core.datafake.state
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.EventId
import com.edmsplus.mobile.core.domain.MeetingActionId
import com.edmsplus.mobile.core.domain.MeetingId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.planner.Attendance
import com.edmsplus.mobile.core.domain.planner.CalendarEntry
import com.edmsplus.mobile.core.domain.planner.CalendarEntryType
import com.edmsplus.mobile.core.domain.planner.EventDraft
import com.edmsplus.mobile.core.domain.planner.MeetingTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

class CalendarTest {
    private fun today(env: Env): LocalDate = env.clock.now().toLocalDateTime(TimeZone.UTC).date

    @Test
    fun `entries are sorted by start and stay inside the requested days`() = runTest {
        val env = Env(this, backgroundScope)
        val today = today(env)
        val entries = env.calendar.entries(today, today.plus(DatePeriod(days = 7))).content()
        assertTrue(entries.isNotEmpty())
        assertEquals(entries.sortedBy { it.startAt }, entries)
        assertTrue(entries.all { it.startAt.toLocalDateTime(TimeZone.UTC).date in today..today.plus(DatePeriod(days = 7)) })
    }

    @Test
    fun `type filter keeps only the chosen kinds`() = runTest {
        val env = Env(this, backgroundScope)
        val today = today(env)
        val events = env.calendar.entries(today.plus(DatePeriod(days = -14)), today.plus(DatePeriod(days = 30)), setOf(CalendarEntryType.EVENT)).content()
        assertTrue(events.isNotEmpty())
        assertTrue(events.all { it is CalendarEntry.EventEntry })
    }

    @Test
    fun `create validates then adds the event to the agenda`() = runTest {
        val env = Env(this, backgroundScope)
        val start = env.clock.now() + 2.hours
        val invalid = env.calendar.createEvent(EventDraft(title = " ", startAt = start, endAt = start - 1.hours))
        val errors = assertIs<DataError.Validation>(invalid.error()).fields
        assertTrue("title" in errors && "endAt" in errors)

        val created = env.calendar.createEvent(EventDraft(title = "Budget check-in", startAt = start, endAt = start + 1.hours, attendees = listOf(UserNo(2)))).value()
        assertEquals("Budget check-in", created.title)
        assertEquals(1, created.attendees.size)
        val agenda = env.calendar.entries(today(env), today(env), setOf(CalendarEntryType.EVENT)).content()
        assertTrue(agenda.any { it is CalendarEntry.EventEntry && it.eventId == created.id })
    }

    @Test
    fun `only the organiser can edit or delete an event`() = runTest {
        val env = Env(this, backgroundScope)
        // ev-lunch is organised by someone else; ev-standup by the user.
        val draft = EventDraft(title = "Moved", startAt = env.clock.now(), endAt = env.clock.now() + 1.hours)
        assertEquals(DataError.Forbidden, env.calendar.updateEvent(EventId("ev-lunch"), draft).error())
        assertEquals(DataError.Forbidden, env.calendar.deleteEvent(EventId("ev-lunch")).error())

        assertEquals("Moved", env.calendar.updateEvent(EventId("ev-standup"), draft).value().title)
        env.calendar.deleteEvent(EventId("ev-standup")).value()
        assertEquals(DataError.NotFound, (env.calendar.event(EventId("ev-standup")).state() as LoadState.Failed).error)
        assertEquals(DataError.NotFound, env.calendar.deleteEvent(EventId("ev-standup")).error())
    }

    @Test
    fun `empty scenario returns no entries and errors fail reads`() = runTest {
        val env = Env(this, backgroundScope)
        env.demo.setScenario(Scenario.Empty)
        val today = today(env)
        assertTrue(env.calendar.entries(today, today.plus(DatePeriod(days = 30))).content().isEmpty())
        env.demo.setScenario(Scenario.Error)
        assertIs<LoadState.Failed>(env.calendar.entries(today, today).state())
    }

    @Test
    fun `google sync is shown as not connected`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(false, env.calendar.googleSync().content().connected)
    }
}

class MeetingTest {
    @Test
    fun `upcoming is soonest first and past is latest first`() = runTest {
        val env = Env(this, backgroundScope)
        val upcoming = env.meetings.meetings(MeetingTime.UPCOMING).content()
        val past = env.meetings.meetings(MeetingTime.PAST).content()
        assertEquals(3, upcoming.size)
        assertEquals(upcoming.sortedBy { it.startAt }, upcoming)
        assertEquals(3, past.size)
        assertEquals(past.sortedByDescending { it.startAt }, past)
    }

    @Test
    fun `attendance updates the meeting and the participant row`() = runTest {
        val env = Env(this, backgroundScope)
        env.meetings.setAttendance(MeetingId("mtg-steering"), Attendance.GOING).value()
        val meeting = env.meetings.meeting(MeetingId("mtg-steering")).content()
        assertEquals(Attendance.GOING, meeting.myAttendance)
        assertEquals(Attendance.GOING, meeting.participants.first { it.person.userNo == UserNo(1) }.attendance)
    }

    @Test
    fun `attendance is locked once minutes are in review or approved`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(DataError.Forbidden, env.meetings.setAttendance(MeetingId("mtg-tender"), Attendance.NOT_GOING).error())
        assertEquals(DataError.Forbidden, env.meetings.setAttendance(MeetingId("mtg-budget"), Attendance.NOT_GOING).error())
        assertEquals(DataError.NotFound, env.meetings.setAttendance(MeetingId("nope"), Attendance.GOING).error())
    }

    @Test
    fun `only my own actions can be ticked`() = runTest {
        val env = Env(this, backgroundScope)
        val id = MeetingId("mtg-ops-weekly")
        env.meetings.setActionDone(id, MeetingActionId("act-1"), true).value()
        assertTrue(env.meetings.meeting(id).content().actions.first { it.id == MeetingActionId("act-1") }.done)
        assertEquals(DataError.Forbidden, env.meetings.setActionDone(id, MeetingActionId("act-2"), true).error())
        assertEquals(DataError.NotFound, env.meetings.setActionDone(id, MeetingActionId("missing"), true).error())
    }

    @Test
    fun `acknowledging published minutes is recorded once`() = runTest {
        val env = Env(this, backgroundScope)
        val id = MeetingId("mtg-ops-weekly")
        assertNull(env.meetings.meeting(id).content().minutes.acknowledgedAt)
        env.meetings.acknowledgeMinutes(id).value()
        val first = env.meetings.meeting(id).content().minutes.acknowledgedAt
        env.meetings.acknowledgeMinutes(id).value()
        assertEquals(first, env.meetings.meeting(id).content().minutes.acknowledgedAt)
        // Minutes still in review do not take acknowledgement.
        assertIs<DataError.Validation>(env.meetings.acknowledgeMinutes(MeetingId("mtg-tender")).error())
    }
}
