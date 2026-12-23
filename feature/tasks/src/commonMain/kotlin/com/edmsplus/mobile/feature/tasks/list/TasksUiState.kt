package com.edmsplus.mobile.feature.tasks.list

import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.domain.tasks.TaskAssignment
import com.edmsplus.mobile.core.domain.tasks.TaskList
import com.edmsplus.mobile.core.domain.tasks.TaskView
import com.edmsplus.mobile.feature.tasks.TaskGrouping
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

enum class TasksMode { List, Month }

/** What the repository was asked for. */
data class TaskQuery(val view: TaskView, val assignment: TaskAssignment, val text: String)

data class TasksUiState(
    val view: TaskView = TaskView.TODAY,
    val mode: TasksMode = TasksMode.List,
    val query: String = "",
    val grouping: TaskGrouping = TaskGrouping.DATE,
    val assignment: TaskAssignment = TaskAssignment.EVERYONE,
    val tasks: LoadState<TaskList> = LoadState.Loading,
    /** The query the loaded [tasks] answer; lags behind the selection while the next list loads. */
    val shownQuery: TaskQuery? = null,
    val me: UserNo? = null,
    /** Read when tasks arrive and when the screen resumes; decides what is overdue. */
    val now: Instant = Instant.DISTANT_PAST,
    val today: LocalDate = LocalDate(1970, 1, 1),
    val monthYear: Int = 1970,
    val monthNumber: Int = 1,
    val selectedDate: LocalDate? = null,
    val showViewSheet: Boolean = false,
    /** Tasks being completed right now, so a second tap cannot double-fire. */
    val completing: Set<TaskId> = emptySet(),
) {
    /** Filters chosen in the view options sheet, shown as a count on its button. */
    val activeFilterCount: Int get() = if (assignment == TaskAssignment.EVERYONE) 0 else 1

    /** The list is narrowed by a search or a filter, so "empty" means "no match". */
    val isFiltered: Boolean get() = query.isNotBlank() || assignment != TaskAssignment.EVERYONE
}

sealed interface TasksAction {
    data class SelectView(val view: TaskView) : TasksAction
    data class ChangeQuery(val query: String) : TasksAction
    data class SelectMode(val mode: TasksMode) : TasksAction
    data class SelectGrouping(val grouping: TaskGrouping) : TasksAction
    data class SelectAssignment(val assignment: TaskAssignment) : TasksAction
    data class SetViewSheet(val visible: Boolean) : TasksAction
    data class Complete(val task: Task) : TasksAction
    data class Undo(val taskId: TaskId) : TasksAction
    data class OpenTask(val taskId: TaskId) : TasksAction
    data object NewTask : TasksAction
    data object Retry : TasksAction
    data object Resumed : TasksAction
    data object PreviousMonth : TasksAction
    data object NextMonth : TasksAction
    data object ThisMonth : TasksAction
    data class SelectDate(val date: LocalDate) : TasksAction
    data class AddForDate(val date: LocalDate) : TasksAction
}

sealed interface TasksEffect {
    data class Navigate(val key: NavKey) : TasksEffect
    data class Completed(val taskId: TaskId, val title: String) : TasksEffect
    data class Failed(val error: DataError) : TasksEffect
}
