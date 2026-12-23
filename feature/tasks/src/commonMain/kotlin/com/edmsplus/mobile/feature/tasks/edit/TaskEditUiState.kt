package com.edmsplus.mobile.feature.tasks.edit

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.tasks.TaskPriority
import kotlin.time.Instant

/** What the New / edit task screen was opened with. Plain data so Koin can pass it as one parameter. */
data class TaskEditArgs(val taskId: String?, val dueDate: String?, val fromMemoId: String?)

data class TaskEditUiState(
    /** Loading the task being edited, or the memo being turned into a task. */
    val load: LoadState<Unit> = LoadState.Loading,
    val form: TaskForm = TaskForm(),
    val initial: TaskForm = TaskForm(),
    val errors: TaskFormErrors = TaskFormErrors(),
    val showErrors: Boolean = false,
    val saving: Boolean = false,
    val people: LoadState<List<Person>> = LoadState.Loading,
    val pickingAssignees: Boolean = false,
    val confirmingDiscard: Boolean = false,
    val isEdit: Boolean = false,
) {
    val hasChanges: Boolean get() = form != initial
    val assigneePeople: List<Person> get() = people.contentOrNull().orEmpty().filter { it.userNo in form.assignees }
}

sealed interface TaskEditAction {
    data class TitleChanged(val value: String) : TaskEditAction
    data class DescriptionChanged(val value: String) : TaskEditAction
    data class StartChanged(val value: Instant?) : TaskEditAction
    data class DueChanged(val value: Instant?) : TaskEditAction
    data class AllDayChanged(val value: Boolean) : TaskEditAction
    data class PriorityChanged(val value: TaskPriority) : TaskEditAction
    data class AssigneesChanged(val userNos: Set<Long>) : TaskEditAction
    data class PickAssignees(val show: Boolean) : TaskEditAction
    data object RetryPeople : TaskEditAction
    data object Save : TaskEditAction
    data object Back : TaskEditAction
    data object ConfirmDiscard : TaskEditAction
    data object KeepEditing : TaskEditAction
    data object Retry : TaskEditAction
}

sealed interface TaskEditEffect {
    data class Saved(val created: Boolean) : TaskEditEffect
    data object Close : TaskEditEffect
    data class Failed(val error: DataError) : TaskEditEffect
}
