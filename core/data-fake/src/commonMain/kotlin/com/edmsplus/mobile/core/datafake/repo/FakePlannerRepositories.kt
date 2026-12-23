package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.isAssignedTo
import com.edmsplus.mobile.core.datafake.store.person
import com.edmsplus.mobile.core.domain.EventId
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.MeetingActionId
import com.edmsplus.mobile.core.domain.MeetingId
import com.edmsplus.mobile.core.domain.planner.Attendance
import com.edmsplus.mobile.core.domain.planner.CalendarEntry
import com.edmsplus.mobile.core.domain.planner.CalendarEntryType
import com.edmsplus.mobile.core.domain.planner.CalendarEvent
import com.edmsplus.mobile.core.domain.planner.CalendarRepository
import com.edmsplus.mobile.core.domain.planner.EventDraft
import com.edmsplus.mobile.core.domain.planner.GoogleSyncState
import com.edmsplus.mobile.core.domain.planner.Meeting
import com.edmsplus.mobile.core.domain.planner.MeetingRepository
import com.edmsplus.mobile.core.domain.planner.MeetingTime
import com.edmsplus.mobile.core.domain.planner.MinutesStatus
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn

internal class FakeCalendarRepository(private val store: FakeStore) : CalendarRepository {
    override fun entries(from: LocalDate, to: LocalDate, types: Set<CalendarEntryType>): Flow<LoadState<List<CalendarEntry>>> = store.observe(empty = emptyList()) { w ->
        val start = from.atStartOfDayIn(store.zone)
        val end = to.atStartOfDayIn(store.zone) + 1.days
        val me = w.me?.userNo
        val events = if (CalendarEntryType.EVENT in types) w.ws.events.map { CalendarEntry.EventEntry(it.id, it.title, it.startAt, it.endAt, it.allDay, it.location) } else emptyList()
        val tasks = if (CalendarEntryType.TASK in types && me != null) {
            w.ws.tasks.filter { it.isAssignedTo(me) }.mapNotNull { t -> t.dueAt?.let { CalendarEntry.TaskEntry(t.id, t.title, it, t.allDay, t.priority, t.isDone) } }
        } else emptyList()
        val meetings = if (CalendarEntryType.MEETING in types) w.ws.meetings.map { CalendarEntry.MeetingEntry(it.id, it.title, it.startAt, it.endAt, it.location) } else emptyList()
        (events + tasks + meetings).filter { it.startAt >= start && it.startAt < end }.sortedBy { it.startAt }
    }

    override fun event(id: EventId): Flow<LoadState<CalendarEvent>> = store.observeEntity { w -> w.ws.events.firstOrNull { it.id == id } }

    private fun validate(draft: EventDraft): DataError.Validation? {
        val errors = buildMap {
            if (draft.title.isBlank()) put("title", "Enter a title")
            if (draft.startAt == null) put("startAt", "Choose a start")
            if (draft.endAt == null) put("endAt", "Choose an end")
            val s = draft.startAt
            val e = draft.endAt
            if (s != null && e != null && e < s) put("endAt", "The end can't be before the start")
        }
        return errors.takeIf { it.isNotEmpty() }?.let { DataError.Validation(it) }
    }

    override suspend fun createEvent(draft: EventDraft): DataResult<CalendarEvent> = store.act {
        validate(draft)?.let { return@act DataResult.Failure(it) }
        val w = store.world.value
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val start = draft.startAt ?: return@act DataResult.Failure(DataError.Validation(mapOf("startAt" to "Choose a start")))
        val end = draft.endAt ?: return@act DataResult.Failure(DataError.Validation(mapOf("endAt" to "Choose an end")))
        val event = CalendarEvent(
            EventId(store.newId("ev")), draft.title.trim(), draft.description.trim(), draft.location.trim().ifEmpty { null }, start, end, draft.allDay,
            draft.attendees.mapNotNull { w.ws.person(it) }, me,
        )
        store.updateWs { it.copy(events = it.events + event) }
        DataResult.Success(event)
    }

    override suspend fun updateEvent(id: EventId, draft: EventDraft): DataResult<CalendarEvent> = store.act {
        val w = store.world.value
        val existing = w.ws.events.firstOrNull { it.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        if (existing.organizer.userNo != w.me?.userNo) return@act DataResult.Failure(DataError.Forbidden)
        validate(draft)?.let { return@act DataResult.Failure(it) }
        val start = draft.startAt ?: return@act DataResult.Failure(DataError.Validation(mapOf("startAt" to "Choose a start")))
        val end = draft.endAt ?: return@act DataResult.Failure(DataError.Validation(mapOf("endAt" to "Choose an end")))
        val updated = existing.copy(
            title = draft.title.trim(), description = draft.description.trim(), location = draft.location.trim().ifEmpty { null }, startAt = start, endAt = end,
            allDay = draft.allDay, attendees = draft.attendees.mapNotNull { w.ws.person(it) },
        )
        store.updateWs { it.copy(events = it.events.map { e -> if (e.id == id) updated else e }) }
        DataResult.Success(updated)
    }

    override suspend fun deleteEvent(id: EventId): DataResult<Unit> = store.act {
        val w = store.world.value
        val existing = w.ws.events.firstOrNull { it.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        if (existing.organizer.userNo != w.me?.userNo) return@act DataResult.Failure(DataError.Forbidden)
        store.updateWs { it.copy(events = it.events.filter { e -> e.id != id }) }
        DataResult.Success(Unit)
    }

    override fun googleSync(): Flow<LoadState<GoogleSyncState>> = store.observeEntity { GoogleSyncState(connected = false) }
}

internal class FakeMeetingRepository(private val store: FakeStore) : MeetingRepository {
    override fun meetings(time: MeetingTime): Flow<LoadState<List<Meeting>>> = store.observe(empty = emptyList()) { w ->
        val now = store.now()
        when (time) {
            MeetingTime.UPCOMING -> w.ws.meetings.filter { it.endAt > now }.sortedBy { it.startAt }
            MeetingTime.PAST -> w.ws.meetings.filter { it.endAt <= now }.sortedByDescending { it.startAt }
        }
    }

    override fun meeting(id: MeetingId): Flow<LoadState<Meeting>> = store.observeEntity { w -> w.ws.meetings.firstOrNull { it.id == id } }

    private fun change(id: MeetingId, transform: (Meeting) -> DataResult<Meeting>): DataResult<Unit> {
        val meeting = store.world.value.ws.meetings.firstOrNull { it.id == id } ?: return DataResult.Failure(DataError.NotFound)
        return when (val result = transform(meeting)) {
            is DataResult.Failure -> result
            is DataResult.Success -> {
                store.updateWs { it.copy(meetings = it.meetings.map { m -> if (m.id == id) result.value else m }) }
                DataResult.Success(Unit)
            }
        }
    }

    override suspend fun setAttendance(id: MeetingId, attendance: Attendance): DataResult<Unit> = store.act {
        val me = store.world.value.me?.userNo
        change(id) { m ->
            if (m.minutes.status == MinutesStatus.IN_REVIEW || m.minutes.status == MinutesStatus.APPROVED) {
                DataResult.Failure(DataError.Forbidden)
            } else {
                DataResult.Success(m.copy(myAttendance = attendance, participants = m.participants.map { if (it.person.userNo == me) it.copy(attendance = attendance) else it }))
            }
        }
    }

    override suspend fun setActionDone(meetingId: MeetingId, actionId: MeetingActionId, done: Boolean): DataResult<Unit> = store.act {
        val me = store.world.value.me?.userNo
        change(meetingId) { m ->
            val action = m.actions.firstOrNull { it.id == actionId } ?: return@change DataResult.Failure(DataError.NotFound)
            if (action.owner.userNo != me) DataResult.Failure(DataError.Forbidden) else DataResult.Success(m.copy(actions = m.actions.map { if (it.id == actionId) it.copy(done = done) else it }))
        }
    }

    override suspend fun acknowledgeMinutes(id: MeetingId): DataResult<Unit> = store.act {
        change(id) { m ->
            if (m.minutes.status != MinutesStatus.PUBLISHED || !m.minutes.requiresAcknowledgement) {
                DataResult.Failure(DataError.Validation(mapOf("id" to "These minutes do not need acknowledgement")))
            } else {
                DataResult.Success(m.copy(minutes = m.minutes.copy(acknowledgedAt = m.minutes.acknowledgedAt ?: store.now())))
            }
        }.also { if (it is DataResult.Success) store.updateWs { d -> d.withRead(ItemTarget.Meeting(id)) } }
    }
}
