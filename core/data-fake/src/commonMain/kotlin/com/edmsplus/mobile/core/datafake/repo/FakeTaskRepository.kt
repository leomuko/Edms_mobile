package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.isAssignedTo
import com.edmsplus.mobile.core.datafake.store.isOverdue
import com.edmsplus.mobile.core.datafake.store.person
import com.edmsplus.mobile.core.domain.Comment
import com.edmsplus.mobile.core.domain.CommentId
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.domain.tasks.TaskAssignment
import com.edmsplus.mobile.core.domain.tasks.TaskDraft
import com.edmsplus.mobile.core.domain.tasks.TaskList
import com.edmsplus.mobile.core.domain.tasks.TaskRepository
import com.edmsplus.mobile.core.domain.tasks.TaskStatus
import com.edmsplus.mobile.core.domain.tasks.TaskSummary
import com.edmsplus.mobile.core.domain.tasks.TaskView
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

internal class FakeTaskRepository(private val store: FakeStore) : TaskRepository {
    override fun tasks(view: TaskView, assignment: TaskAssignment, query: String): Flow<LoadState<TaskList>> =
        store.observe(empty = TaskList(emptyList(), TaskSummary(0, 0))) { w ->
            val me = w.me?.userNo ?: return@observe TaskList(emptyList(), TaskSummary(0, 0))
            val now = store.now()
            val today = store.startOfToday()
            val tomorrow = today + 1.days
            val scoped = w.ws.tasks.filter {
                when (assignment) {
                    TaskAssignment.EVERYONE -> true
                    TaskAssignment.ASSIGNED_TO_ME -> it.isAssignedTo(me)
                    TaskAssignment.CREATED_BY_ME -> it.creator.userNo == me
                }
            }
            val open = scoped.filter { !it.isDone }
            val summary = TaskSummary(
                dueToday = open.count { t -> !t.isOverdue(now, today) && t.dueAt?.let { it >= today && it < tomorrow } == true },
                overdue = open.count { it.isOverdue(now, today) },
            )
            val q = query.trim()
            val byView = when (view) {
                TaskView.TODAY -> open.filter { t -> t.dueAt?.let { it < tomorrow } == true }.sortedBy { it.dueAt }
                TaskView.UPCOMING -> open.filter { t -> t.dueAt?.let { it >= tomorrow } == true }.sortedBy { it.dueAt }
                TaskView.ALL -> open.sortedBy { it.dueAt ?: Instant.DISTANT_FUTURE } + scoped.filter { it.isDone }.sortedByDescending { it.completedAt }
                TaskView.COMPLETED -> scoped.filter { it.isDone }.sortedByDescending { it.completedAt }
            }
            TaskList(byView.filter { q.isEmpty() || it.title.contains(q, true) || it.description.contains(q, true) }, summary)
        }

    override fun task(id: TaskId): Flow<LoadState<Task>> = store.observeEntity { w -> w.ws.tasks.firstOrNull { it.id == id } }

    private fun validate(draft: TaskDraft): DataError.Validation? {
        val errors = buildMap {
            if (draft.title.isBlank()) put("title", "Enter a title")
            val start = draft.startAt
            val due = draft.dueAt
            if (start != null && due != null && due < start) put("dueAt", "Due date can't be before the start")
            val ws = store.world.value.ws
            if (draft.assignees.any { ws.person(it) == null }) put("assignees", "Choose colleagues from this workspace")
        }
        return errors.takeIf { it.isNotEmpty() }?.let { DataError.Validation(it) }
    }

    override suspend fun create(draft: TaskDraft): DataResult<Task> = store.act {
        validate(draft)?.let { return@act DataResult.Failure(it) }
        val w = store.world.value
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val assignees = draft.assignees.ifEmpty { listOf(me.userNo) }.mapNotNull { w.ws.person(it) }
        val task = Task(
            TaskId(store.newId("task")), draft.title.trim(), draft.description.trim(), draft.startAt, draft.dueAt, draft.allDay, draft.priority, TaskStatus.TODO,
            assignees, me, store.now(), null, draft.linkedItem, emptyList(),
        )
        store.updateWs { it.copy(tasks = it.tasks + task) }
        DataResult.Success(task)
    }

    override suspend fun update(id: TaskId, draft: TaskDraft): DataResult<Task> = store.act {
        val existing = store.world.value.ws.tasks.firstOrNull { it.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        validate(draft)?.let { return@act DataResult.Failure(it) }
        val ws = store.world.value.ws
        val updated = existing.copy(
            title = draft.title.trim(), description = draft.description.trim(), startAt = draft.startAt, dueAt = draft.dueAt, allDay = draft.allDay, priority = draft.priority,
            assignees = draft.assignees.mapNotNull { ws.person(it) }.ifEmpty { existing.assignees }, linkedItem = draft.linkedItem ?: existing.linkedItem,
        )
        store.updateWs { it.copy(tasks = it.tasks.map { t -> if (t.id == id) updated else t }) }
        DataResult.Success(updated)
    }

    private fun change(id: TaskId, transform: (Task) -> Task): DataResult<Unit> {
        if (store.world.value.ws.tasks.none { it.id == id }) return DataResult.Failure(DataError.NotFound)
        store.updateWs { it.copy(tasks = it.tasks.map { t -> if (t.id == id) transform(t) else t }) }
        return DataResult.Success(Unit)
    }

    override suspend fun complete(id: TaskId): DataResult<Unit> = store.act {
        change(id) { it.copy(status = TaskStatus.DONE, completedAt = store.now()) }.also { r ->
            if (r is DataResult.Success) store.updateWs { it.withRead(ItemTarget.Task(id)) }
        }
    }

    override suspend fun reopen(id: TaskId): DataResult<Unit> = store.act { change(id) { it.copy(status = TaskStatus.TODO, completedAt = null) } }

    override suspend fun delete(id: TaskId): DataResult<Unit> = store.act {
        if (store.world.value.ws.tasks.none { it.id == id }) return@act DataResult.Failure(DataError.NotFound)
        store.updateWs { it.copy(tasks = it.tasks.filter { t -> t.id != id }) }
        DataResult.Success(Unit)
    }

    override suspend fun comment(id: TaskId, text: String): DataResult<Comment> = store.act {
        val me = store.world.value.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        if (text.isBlank()) return@act DataResult.Failure(DataError.Validation(mapOf("text" to "Write a comment")))
        val comment = Comment(CommentId(store.newId("c")), me, text.trim(), store.now())
        change(id) { it.copy(comments = it.comments + comment) }.let { if (it is DataResult.Failure) it else DataResult.Success(comment) }
    }
}
