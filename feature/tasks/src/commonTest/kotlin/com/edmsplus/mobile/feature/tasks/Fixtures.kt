package com.edmsplus.mobile.feature.tasks

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.Comment
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.DraftId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.communications.MemoCounts
import com.edmsplus.mobile.core.domain.communications.MemoDraft
import com.edmsplus.mobile.core.domain.communications.MemoFilter
import com.edmsplus.mobile.core.domain.communications.MemoPage
import com.edmsplus.mobile.core.domain.communications.MemoPriority
import com.edmsplus.mobile.core.domain.communications.MemoRepository
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.core.domain.parseBody
import com.edmsplus.mobile.core.domain.people.Department
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.people.Role
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.session.WorkspaceRole
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.domain.tasks.TaskAssignment
import com.edmsplus.mobile.core.domain.tasks.TaskDraft
import com.edmsplus.mobile.core.domain.tasks.TaskList
import com.edmsplus.mobile.core.domain.tasks.TaskPriority
import com.edmsplus.mobile.core.domain.tasks.TaskRepository
import com.edmsplus.mobile.core.domain.tasks.TaskStatus
import com.edmsplus.mobile.core.domain.tasks.TaskSummary
import com.edmsplus.mobile.core.domain.tasks.TaskView
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

val Me = person(1, "Amara Okello")
val Colleague = person(2, "Daniel Mwangi")

fun person(no: Long, name: String) = Person(
    userNo = UserNo(no), name = name, email = "user$no@example.com", jobTitle = "Analyst",
    department = "Operations", departmentId = DepartmentId(1), avatarSeed = no.toInt(),
)

fun task(
    id: String,
    title: String = "Task $id",
    dueAt: Instant? = null,
    allDay: Boolean = false,
    priority: TaskPriority = TaskPriority.P3,
    status: TaskStatus = TaskStatus.TODO,
    assignees: List<Person> = listOf(Me),
    startAt: Instant? = null,
) = Task(
    id = TaskId(id), title = title, description = "", startAt = startAt, dueAt = dueAt, allDay = allDay,
    priority = priority, status = status, assignees = assignees, creator = Me,
    createdAt = Instant.parse("2026-01-01T00:00:00Z"), completedAt = null, linkedItem = null,
    comments = emptyList(),
)

fun memo(id: String = "memo-1", subject: String = "Year-end close", priority: MemoPriority = MemoPriority.HIGH, due: Instant? = null) = Memo(
    id = MemoId(id), reference = "MEM/1", subject = subject, body = parseBody("Body"), preview = "Please finish the close.",
    sender = Colleague, to = listOf(Me), cc = emptyList(), thru = emptyList(),
    sentAt = Instant.parse("2026-01-01T00:00:00Z"), priority = priority, requiredResponse = RequiredResponse.ACKNOWLEDGE,
    responseDueAt = due, sentByMe = false, readAt = null, acknowledgedAt = null, response = null,
    attachments = emptyList(), comments = emptyList(), recipients = emptyList(), pdfFileId = FileId("f"),
)

/** In-memory tasks. [failNext] makes the next action fail once. */
class FakeTasks(initial: List<Task> = emptyList()) : TaskRepository {
    val all = MutableStateFlow(initial)
    var failNext: DataError? = null
    val created = mutableListOf<TaskDraft>()
    val updated = mutableListOf<Pair<TaskId, TaskDraft>>()
    val queries = mutableListOf<Triple<TaskView, TaskAssignment, String>>()

    private fun <T> guarded(value: T): DataResult<T> =
        failNext?.let { error -> failNext = null; DataResult.Failure(error) } ?: DataResult.Success(value)

    override fun tasks(view: TaskView, assignment: TaskAssignment, query: String): Flow<LoadState<TaskList>> {
        queries += Triple(view, assignment, query)
        return all.map { LoadState.Content(TaskList(it.filter { t -> query.isBlank() || t.title.contains(query, true) }, TaskSummary(1, 1))) }
    }

    override fun task(id: TaskId): Flow<LoadState<Task>> =
        all.map { list -> list.firstOrNull { it.id == id }?.let { LoadState.Content(it) } ?: LoadState.Failed(DataError.NotFound) }

    override suspend fun create(draft: TaskDraft): DataResult<Task> {
        created += draft
        val made = task("new-${created.size}", draft.title)
        return guarded(made)
    }

    override suspend fun update(id: TaskId, draft: TaskDraft): DataResult<Task> {
        updated += id to draft
        return guarded(task(id.value, draft.title))
    }

    override suspend fun complete(id: TaskId): DataResult<Unit> =
        guarded(Unit).also { if (it is DataResult.Success) setStatus(id, TaskStatus.DONE) }

    override suspend fun reopen(id: TaskId): DataResult<Unit> =
        guarded(Unit).also { if (it is DataResult.Success) setStatus(id, TaskStatus.TODO) }

    override suspend fun delete(id: TaskId): DataResult<Unit> =
        guarded(Unit).also { if (it is DataResult.Success) all.value = all.value.filterNot { t -> t.id == id } }

    override suspend fun comment(id: TaskId, text: String): DataResult<Comment> = DataResult.Failure(DataError.Offline)

    private fun setStatus(id: TaskId, status: TaskStatus) {
        all.value = all.value.map { if (it.id == id) it.copy(status = status) else it }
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

class FakeDirectory(private val people: List<Person> = listOf(Me, Colleague), var failure: DataError? = null) : DirectoryRepository {
    override fun people(query: String, departmentId: DepartmentId?): Flow<LoadState<List<Person>>> =
        flowOf(failure?.let { LoadState.Failed(it) } ?: LoadState.Content(people))
    override fun departments(): Flow<LoadState<List<Department>>> = flowOf(LoadState.Content(emptyList()))
    override fun roles(): Flow<LoadState<List<Role>>> = flowOf(LoadState.Content(emptyList()))
    override suspend fun person(userNo: UserNo): DataResult<Person> = DataResult.Success(people.first { it.userNo == userNo })
}

class FakeMemos(private val memos: List<Memo> = emptyList()) : MemoRepository {
    override fun memo(id: MemoId): Flow<LoadState<Memo>> =
        flowOf(memos.firstOrNull { it.id == id }?.let { LoadState.Content(it) } ?: LoadState.Failed(DataError.NotFound))
    override fun memos(filter: MemoFilter, query: String, limit: Int): Flow<LoadState<MemoPage>> = unused()
    override fun counts(): Flow<LoadState<MemoCounts>> = unused()
    override fun drafts(): Flow<LoadState<List<MemoDraft>>> = unused()
    override suspend fun markRead(id: MemoId) = unused()
    override suspend fun markUnread(id: MemoId) = unused()
    override suspend fun acknowledge(id: MemoId) = unused()
    override suspend fun respond(id: MemoId, text: String) = unused()
    override suspend fun comment(id: MemoId, text: String) = unused()
    override suspend fun saveDraft(draft: MemoDraft) = unused()
    override suspend fun draft(id: DraftId) = unused()
    override suspend fun discardDraft(id: DraftId) = unused()
    override suspend fun resolveRecipients(draft: MemoDraft) = unused()
    override suspend fun send(draft: MemoDraft) = unused()
    private fun unused(): Nothing = error("not used by these tests")
}
