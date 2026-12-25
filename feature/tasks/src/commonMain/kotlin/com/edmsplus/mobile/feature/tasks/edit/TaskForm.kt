package com.edmsplus.mobile.feature.tasks.edit

import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.communications.MemoPriority
import com.edmsplus.mobile.core.domain.tasks.LinkedItem
import com.edmsplus.mobile.core.domain.tasks.TaskDraft
import com.edmsplus.mobile.core.domain.tasks.TaskPriority
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

/** What the user has typed into the task form. */
data class TaskForm(
    val title: String = "",
    val description: String = "",
    val assignees: List<UserNo> = emptyList(),
    val startAt: Instant? = null,
    val dueAt: Instant? = null,
    val allDay: Boolean = false,
    val priority: TaskPriority = TaskPriority.P3,
    val linkedItem: LinkedItem? = null,
) {
    fun toDraft() = TaskDraft(
        title = title.trim(),
        description = description.trim(),
        assignees = assignees,
        startAt = startAt,
        dueAt = dueAt,
        allDay = allDay,
        priority = priority,
        linkedItem = linkedItem,
    )
}

enum class TitleError { Required, TooLong }

enum class DueError { BeforeStart }

data class TaskFormErrors(val title: TitleError? = null, val due: DueError? = null) {
    val any: Boolean get() = title != null || due != null
}

/** Rules of the task form: a title is required and the due time cannot come before the start. */
object TaskFormRules {
    const val MAX_TITLE = 120

    /** Cuts a title made by the app, such as "Copy of …", to the limit without splitting an emoji. */
    fun fitTitle(title: String): String {
        if (title.length <= MAX_TITLE) return title
        val cut = title.take(MAX_TITLE)
        return (if (cut.last().isHighSurrogate()) cut.dropLast(1) else cut).trimEnd()
    }

    fun validate(form: TaskForm): TaskFormErrors {
        val start = form.startAt
        val due = form.dueAt
        return TaskFormErrors(
            title = when {
                form.title.isBlank() -> TitleError.Required
                form.title.trim().length > MAX_TITLE -> TitleError.TooLong
                else -> null
            },
            due = if (start != null && due != null && due < start) DueError.BeforeStart else null,
        )
    }

    /** Switching "All day" keeps the days chosen but drops the time of day, so the dates don't shift. */
    fun withAllDay(form: TaskForm, allDay: Boolean, zone: TimeZone): TaskForm {
        if (!allDay) return form.copy(allDay = false)
        fun Instant.dayStart() = toLocalDateTime(zone).date.atStartOfDayIn(zone)
        return form.copy(allDay = true, startAt = form.startAt?.dayStart(), dueAt = form.dueAt?.dayStart())
    }

    /** A task added from a day of the month view is due at the end of that working day. */
    fun dueOnDate(date: LocalDate, zone: TimeZone): Instant = date.atStartOfDayIn(zone) + 17.hours

    /** A follow-up task for [memo]: linked to it, due when the response is due, urgency carried over. */
    fun fromMemo(memo: Memo): TaskForm = TaskForm(
        title = memo.subject,
        description = memo.preview,
        dueAt = memo.responseDueAt,
        priority = when (memo.priority) {
            MemoPriority.URGENT -> TaskPriority.P1
            MemoPriority.HIGH -> TaskPriority.P2
            MemoPriority.NORMAL -> TaskPriority.P3
            MemoPriority.LOW -> TaskPriority.P4
        },
        linkedItem = LinkedItem(ItemTarget.Memo(memo.id), memo.subject),
    )
}
