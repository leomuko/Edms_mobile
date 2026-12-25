package com.edmsplus.mobile.core.domain.tasks

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.Comment
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.people.Person
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/** ASSUMPTION(api): the API sends `urgent|high|normal|low`; P1 is urgent, P4 low. */
enum class TaskPriority { P1, P2, P3, P4 }

/** ASSUMPTION(api): the collection documents `todo`; the others are guesses. */
enum class TaskStatus { TODO, IN_PROGRESS, DONE }

/** The item a task was created from, shown as "Linked item". */
data class LinkedItem(val target: ItemTarget, val title: String)

data class Task(
    val id: TaskId,
    val title: String,
    val description: String,
    val startAt: Instant?,
    val dueAt: Instant?,
    val allDay: Boolean,
    val priority: TaskPriority,
    val status: TaskStatus,
    val assignees: List<Person>,
    val creator: Person,
    val createdAt: Instant,
    val completedAt: Instant?,
    val linkedItem: LinkedItem?,
    val comments: List<Comment>,
) {
    val isDone: Boolean get() = status == TaskStatus.DONE
}

enum class TaskView { TODAY, UPCOMING, ALL, COMPLETED }

enum class TaskAssignment { EVERYONE, ASSIGNED_TO_ME, CREATED_BY_ME }

/** "4 due, 1 overdue": [dueToday] counts open tasks due today, [overdue] open tasks due before today. */
data class TaskSummary(val dueToday: Int, val overdue: Int)

/**
 * [items] are already filtered by view, assignment and query. Order: TODAY lists overdue first, then by
 * due time; UPCOMING by due time; ALL open tasks by due time (no due date last) then completed; COMPLETED newest first.
 * The month view uses [TaskView.ALL] and places tasks by `dueAt`.
 */
data class TaskList(val items: List<Task>, val summary: TaskSummary)

data class TaskDraft(
    val title: String = "",
    val description: String = "",
    val assignees: List<UserNo> = emptyList(),
    val startAt: Instant? = null,
    val dueAt: Instant? = null,
    val allDay: Boolean = false,
    val priority: TaskPriority = TaskPriority.P3,
    val linkedItem: LinkedItem? = null,
)

interface TaskRepository {
    /** Pass [TaskAssignment.EVERYONE] to see all tasks of the workspace the user can see. */
    fun tasks(
        view: TaskView,
        assignment: TaskAssignment = TaskAssignment.EVERYONE,
        query: String = "",
    ): Flow<LoadState<TaskList>>

    fun task(id: TaskId): Flow<LoadState<Task>>

    /** `Validation`: `title` required, `dueAt` must not be before `startAt`. No assignees means the user. */
    suspend fun create(draft: TaskDraft): DataResult<Task>

    suspend fun update(id: TaskId, draft: TaskDraft): DataResult<Task>

    suspend fun complete(id: TaskId): DataResult<Unit>

    /** Undo of [complete]. */
    suspend fun reopen(id: TaskId): DataResult<Unit>

    suspend fun delete(id: TaskId): DataResult<Unit>

    suspend fun comment(id: TaskId, text: String): DataResult<Comment>
}
