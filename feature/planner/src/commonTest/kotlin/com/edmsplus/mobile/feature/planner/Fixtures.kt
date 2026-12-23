package com.edmsplus.mobile.feature.planner

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.EventId
import com.edmsplus.mobile.core.domain.MeetingActionId
import com.edmsplus.mobile.core.domain.MeetingId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.parseBody
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.planner.Attendance
import com.edmsplus.mobile.core.domain.planner.CalendarEntry
import com.edmsplus.mobile.core.domain.planner.CalendarEntryType
import com.edmsplus.mobile.core.domain.planner.CalendarEvent
import com.edmsplus.mobile.core.domain.planner.CalendarRepository
import com.edmsplus.mobile.core.domain.planner.EventDraft
import com.edmsplus.mobile.core.domain.planner.GoogleSyncState
import com.edmsplus.mobile.core.domain.planner.Meeting
import com.edmsplus.mobile.core.domain.planner.MeetingAction
import com.edmsplus.mobile.core.domain.planner.MeetingRepository
import com.edmsplus.mobile.core.domain.planner.MeetingTime
import com.edmsplus.mobile.core.domain.planner.Minutes
import com.edmsplus.mobile.core.domain.planner.MinutesStatus
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.session.WorkspaceRole
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

fun person(no: Long, name: String = "Person $no") = Person(
    UserNo(no), name, "user$no@example.com", "Analyst", "Operations", DepartmentId(1), no.toInt(),
)

val Me = person(1, "Amara Okello")
val Colleague = person(2, "Daniel Mwangi")

fun instant(text: String): Instant = Instant.parse(text)

fun eventEntry(id: String, start: String, end: String, allDay: Boolean = false) =
    CalendarEntry.EventEntry(EventId(id), id, instant(start), instant(end), allDay, null)

fun meeting(
    status: MinutesStatus = MinutesStatus.PUBLISHED,
    requiresAcknowledgement: Boolean = true,
    attendance: Attendance? = null,
    owner: Person = Me,
) = Meeting(
    id = MeetingId("m"),
    title = "Steering",
    startAt = instant("2026-06-10T09:00:00Z"),
    endAt = instant("2026-06-10T10:00:00Z"),
    location = null,
    chair = Colleague,
    secretary = Colleague,
    agenda = emptyList(),
    participants = emptyList(),
    myAttendance = attendance,
    minutes = Minutes(status, parseBody("Body"), null, null, requiresAcknowledgement),
    actions = listOf(MeetingAction(MeetingActionId("a"), "Send budget", owner, null, false)),
)

class FakeCalendar(
    var entries: List<CalendarEntry> = emptyList(),
    events: List<CalendarEvent> = emptyList(),
) : CalendarRepository {
    val all = MutableStateFlow(events)
    val ranges = mutableListOf<Pair<LocalDate, LocalDate>>()
    val created = mutableListOf<EventDraft>()
    val deleted = mutableListOf<EventId>()
    var failNext: DataError? = null
    var loadError: DataError? = null
    /** When set, actions wait for it, to try a second tap while the first is running. */
    var gate: CompletableDeferred<Unit>? = null

    private fun <T> guarded(value: T): DataResult<T> =
        failNext?.let { failNext = null; DataResult.Failure(it) } ?: DataResult.Success(value)

    override fun entries(from: LocalDate, to: LocalDate, types: Set<CalendarEntryType>): Flow<LoadState<List<CalendarEntry>>> {
        ranges += from to to
        return flowOf(loadError?.let { LoadState.Failed(it) } ?: LoadState.Content(entries))
    }

    override fun event(id: EventId): Flow<LoadState<CalendarEvent>> = all.map { list ->
        loadError?.let { return@map LoadState.Failed(it) }
        list.firstOrNull { it.id == id }?.let { LoadState.Content(it) } ?: LoadState.Failed(DataError.NotFound)
    }

    override suspend fun createEvent(draft: EventDraft): DataResult<CalendarEvent> {
        created += draft
        gate?.await()
        return guarded(event("new"))
    }

    override suspend fun updateEvent(id: EventId, draft: EventDraft): DataResult<CalendarEvent> = guarded(event(id.value))

    override suspend fun deleteEvent(id: EventId): DataResult<Unit> {
        gate?.await()
        return guarded(Unit).also {
            if (it is DataResult.Success) {
                deleted += id
                all.value = all.value.filterNot { e -> e.id == id }
            }
        }
    }

    override fun googleSync(): Flow<LoadState<GoogleSyncState>> = flowOf(LoadState.Content(GoogleSyncState(false)))
}

fun event(id: String, organizer: Person = Me) = CalendarEvent(
    EventId(id), "Planning", "", null, instant("2026-06-10T09:00:00Z"), instant("2026-06-10T10:00:00Z"),
    false, emptyList(), organizer,
)

class FakeMeetings(initial: Meeting = meeting()) : MeetingRepository {
    val current = MutableStateFlow(initial)
    val attendanceSet = mutableListOf<Attendance>()
    val doneSet = mutableListOf<Boolean>()
    var acknowledged = 0
    var failNext: DataError? = null
    var loadError: DataError? = null
    var gate: CompletableDeferred<Unit>? = null

    private fun result(change: () -> Unit): DataResult<Unit> =
        failNext?.let { failNext = null; DataResult.Failure(it) } ?: DataResult.Success(Unit).also { change() }

    override fun meetings(time: MeetingTime): Flow<LoadState<List<Meeting>>> = current.map {
        loadError?.let { error -> return@map LoadState.Failed(error) }
        LoadState.Content(if (time == MeetingTime.UPCOMING) listOf(it) else emptyList())
    }

    override fun meeting(id: MeetingId): Flow<LoadState<Meeting>> = current.map {
        loadError?.let { error -> LoadState.Failed(error) } ?: LoadState.Content(it)
    }

    override suspend fun setAttendance(id: MeetingId, attendance: Attendance) = result { attendanceSet += attendance }

    override suspend fun setActionDone(meetingId: MeetingId, actionId: MeetingActionId, done: Boolean) =
        result { doneSet += done }

    override suspend fun acknowledgeMinutes(id: MeetingId): DataResult<Unit> {
        gate?.await()
        return result { acknowledged++ }
    }
}

class FakeSession(user: Person = Me) : SessionRepository {
    override val session: StateFlow<Session> =
        MutableStateFlow(Session.Active(user, Workspace(WorkspaceId(1), "Northwind", WorkspaceRole.NORMAL, 10)))
    override suspend fun signIn(email: String, password: String, keepSignedIn: Boolean) = unused()
    override suspend fun signInWithGoogle(keepSignedIn: Boolean) = unused()
    override suspend fun signInWithMicrosoft(keepSignedIn: Boolean) = unused()
    override suspend fun register(fullName: String, email: String, password: String) = unused()
    override suspend fun resendVerification(email: String) = unused()
    override suspend fun requestPasswordReset(email: String) = unused()
    override suspend fun selectWorkspace(id: WorkspaceId) = unused()
    override suspend fun switchWorkspace(id: WorkspaceId) = unused()
    override suspend fun signOut() = Unit
    private fun unused(): DataResult<Unit> = error("not used by these tests")
}
