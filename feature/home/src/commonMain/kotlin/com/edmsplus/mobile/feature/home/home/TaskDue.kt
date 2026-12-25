package com.edmsplus.mobile.feature.home.home

import com.edmsplus.mobile.core.domain.tasks.Task
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** How a task row describes its deadline. */
internal sealed interface TaskDue {
    data object None : TaskDue
    data class AllDay(val overdue: Boolean) : TaskDue
    data class At(val at: Instant, val overdue: Boolean) : TaskDue

    val isOverdue: Boolean
        get() = when (this) {
            None -> false
            is AllDay -> overdue
            is At -> overdue
        }
}

/** All-day tasks become overdue only after their day ends, matching the repository. */
internal fun Task.dueStatus(now: Instant, zone: TimeZone): TaskDue {
    val due = dueAt ?: return TaskDue.None
    return if (allDay) {
        TaskDue.AllDay(overdue = due.toLocalDateTime(zone).date < now.toLocalDateTime(zone).date)
    } else {
        TaskDue.At(due, overdue = due < now)
    }
}
