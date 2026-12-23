package com.edmsplus.mobile.core.domain.planner

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.BodyBlock
import com.edmsplus.mobile.core.domain.EventId
import com.edmsplus.mobile.core.domain.MeetingActionId
import com.edmsplus.mobile.core.domain.MeetingId
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.tasks.TaskPriority
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

enum class CalendarEntryType { EVENT, TASK, MEETING }

/** One line of the agenda. Tap [EventEntry] -> `EventDetail`, [TaskEntry] -> `TaskDetail`, [MeetingEntry] -> `MeetingDetail`. */
sealed interface CalendarEntry {
    val title: String
    val startAt: Instant
    val endAt: Instant?
    val allDay: Boolean
    val type: CalendarEntryType

    data class EventEntry(
        val eventId: EventId,
        override val title: String,
        override val startAt: Instant,
        override val endAt: Instant?,
        override val allDay: Boolean,
        val location: String?,
    ) : CalendarEntry {
        override val type get() = CalendarEntryType.EVENT
    }

    /** A task shown on its due date. */
    data class TaskEntry(
        val taskId: TaskId,
        override val title: String,
        override val startAt: Instant,
        override val allDay: Boolean,
        val priority: TaskPriority,
        val done: Boolean,
    ) : CalendarEntry {
        override val endAt: Instant? get() = null
        override val type get() = CalendarEntryType.TASK
    }

    data class MeetingEntry(
        val meetingId: MeetingId,
        override val title: String,
        override val startAt: Instant,
        override val endAt: Instant?,
        val location: String?,
    ) : CalendarEntry {
        override val allDay: Boolean get() = false
        override val type get() = CalendarEntryType.MEETING
    }
}

data class CalendarEvent(
    val id: EventId,
    val title: String,
    val description: String,
    val location: String?,
    val startAt: Instant,
    val endAt: Instant,
    val allDay: Boolean,
    val attendees: List<Person>,
    val organizer: Person,
)

data class EventDraft(
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val startAt: Instant? = null,
    val endAt: Instant? = null,
    val allDay: Boolean = false,
    val attendees: List<UserNo> = emptyList(),
)

/** Google sync is shown but off: "Connect on the web". */
data class GoogleSyncState(val connected: Boolean)

interface CalendarRepository {
    /** Entries starting on days [from]..[to] inclusive (in the workspace time zone), sorted by start. */
    fun entries(
        from: LocalDate,
        to: LocalDate,
        types: Set<CalendarEntryType> = CalendarEntryType.entries.toSet(),
    ): Flow<LoadState<List<CalendarEntry>>>

    fun event(id: EventId): Flow<LoadState<CalendarEvent>>

    /** `Validation`: `title`, `startAt`, `endAt` (not before start). */
    suspend fun createEvent(draft: EventDraft): DataResult<CalendarEvent>

    /** `Forbidden` for events the user did not organise. */
    suspend fun updateEvent(id: EventId, draft: EventDraft): DataResult<CalendarEvent>

    suspend fun deleteEvent(id: EventId): DataResult<Unit>

    fun googleSync(): Flow<LoadState<GoogleSyncState>>
}

enum class Attendance { GOING, NOT_GOING, MAYBE }

enum class MinutesStatus { NONE, DRAFT, IN_REVIEW, APPROVED, PUBLISHED }

data class AgendaItem(val title: String, val presenter: Person?, val minutes: Int?)

data class Participant(val person: Person, val attendance: Attendance?)

data class MeetingAction(
    val id: MeetingActionId,
    val text: String,
    val owner: Person,
    val dueAt: Instant?,
    val done: Boolean,
)

data class Minutes(
    val status: MinutesStatus,
    val body: List<BodyBlock>,
    val publishedAt: Instant?,
    /** Published minutes the user must acknowledge show a button until this is set. */
    val acknowledgedAt: Instant?,
    val requiresAcknowledgement: Boolean,
)

data class Meeting(
    val id: MeetingId,
    val title: String,
    val startAt: Instant,
    val endAt: Instant,
    val location: String?,
    val chair: Person,
    val secretary: Person,
    val agenda: List<AgendaItem>,
    val participants: List<Participant>,
    val myAttendance: Attendance?,
    val minutes: Minutes,
    val actions: List<MeetingAction>,
)

enum class MeetingTime { UPCOMING, PAST }

interface MeetingRepository {
    /** UPCOMING soonest first, PAST latest first. */
    fun meetings(time: MeetingTime): Flow<LoadState<List<Meeting>>>

    fun meeting(id: MeetingId): Flow<LoadState<Meeting>>

    /** `Forbidden` while minutes are in review or approved (the API locks attendance). */
    suspend fun setAttendance(id: MeetingId, attendance: Attendance): DataResult<Unit>

    /** Only actions owned by the user; `Forbidden` otherwise. */
    suspend fun setActionDone(meetingId: MeetingId, actionId: MeetingActionId, done: Boolean): DataResult<Unit>

    /** Only published minutes that require it. */
    suspend fun acknowledgeMinutes(id: MeetingId): DataResult<Unit>
}
