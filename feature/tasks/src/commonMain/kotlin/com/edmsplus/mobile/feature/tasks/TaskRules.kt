package com.edmsplus.mobile.feature.tasks

import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.domain.tasks.TaskPriority
import com.edmsplus.mobile.core.domain.tasks.TaskStatus
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** How the list is split into sections. */
enum class TaskGrouping { DATE, PRIORITY, STATUS }

/** What a section stands for; the screen turns it into a heading. */
sealed interface GroupKey {
    data object Overdue : GroupKey
    data class Day(val date: LocalDate) : GroupKey
    data object NoDate : GroupKey
    data object Completed : GroupKey
    data class Priority(val priority: TaskPriority) : GroupKey
    data class Status(val status: TaskStatus) : GroupKey
}

data class TaskGroup(val key: GroupKey, val tasks: List<Task>)

/** Pure rules for the task list, kept free of the UI so they can be tested on their own. */
object TaskRules {
    /** The calendar day a task is due on, in [zone]. */
    fun dueDate(task: Task, zone: TimeZone): LocalDate? = task.dueAt?.toLocalDateTime(zone)?.date

    /** Open and past due. An all-day task is overdue only once its day has ended. */
    fun isOverdue(task: Task, now: Instant, zone: TimeZone): Boolean {
        if (task.isDone) return false
        val due = task.dueAt ?: return false
        return if (task.allDay) {
            due.toLocalDateTime(zone).date < now.toLocalDateTime(zone).date
        } else {
            due < now
        }
    }

    /**
     * Splits [tasks] (already ordered by the repository) into sections. By date: overdue first, then one
     * section per day, then tasks without a date; done tasks form their own section.
     */
    fun group(tasks: List<Task>, grouping: TaskGrouping, now: Instant, zone: TimeZone): List<TaskGroup> =
        when (grouping) {
            TaskGrouping.DATE -> groupByDate(tasks, now, zone)
            TaskGrouping.PRIORITY -> TaskPriority.entries.mapNotNull { priority ->
                tasks.filter { it.priority == priority }.takeIf { it.isNotEmpty() }
                    ?.let { TaskGroup(GroupKey.Priority(priority), it) }
            }
            TaskGrouping.STATUS -> listOf(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.DONE).mapNotNull { status ->
                tasks.filter { it.status == status }.takeIf { it.isNotEmpty() }
                    ?.let { TaskGroup(GroupKey.Status(status), it) }
            }
        }

    private fun groupByDate(tasks: List<Task>, now: Instant, zone: TimeZone): List<TaskGroup> {
        val (done, open) = tasks.partition { it.isDone }
        val (overdue, rest) = open.partition { isOverdue(it, now, zone) }
        val groups = mutableListOf<TaskGroup>()
        if (overdue.isNotEmpty()) groups += TaskGroup(GroupKey.Overdue, overdue)
        byDueDate(rest, zone)
            .entries.sortedBy { it.key }
            .forEach { (date, items) -> groups += TaskGroup(GroupKey.Day(date), items) }
        rest.filter { it.dueAt == null }.takeIf { it.isNotEmpty() }?.let { groups += TaskGroup(GroupKey.NoDate, it) }
        if (done.isNotEmpty()) groups += TaskGroup(GroupKey.Completed, done)
        return groups
    }

    /** Dots for the month grid: one tone per priority due that day, most urgent first, at most three. */
    fun monthMarkers(tasks: List<Task>, zone: TimeZone): Map<LocalDate, List<Tone>> =
        byDueDate(tasks.filterNot { it.isDone }, zone)
            .mapValues { (_, day) -> day.map { it.priority }.distinct().sorted().map { it.tone() }.take(3) }

    /** Tasks without a due date are left out. */
    private fun byDueDate(tasks: List<Task>, zone: TimeZone): Map<LocalDate, List<Task>> =
        tasks.mapNotNull { task -> dueDate(task, zone)?.let { it to task } }.groupBy({ it.first }, { it.second })

    fun tasksOn(tasks: List<Task>, date: LocalDate, zone: TimeZone): List<Task> =
        tasks.filter { dueDate(it, zone) == date }
}

fun TaskPriority.tone(): Tone = when (this) {
    TaskPriority.P1 -> Tone.Danger
    TaskPriority.P2 -> Tone.Warning
    TaskPriority.P3 -> Tone.Info
    TaskPriority.P4 -> Tone.Neutral
}
