package com.edmsplus.mobile.feature.tasks.detail

import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.tasks.Task

data class TaskDetailUiState(
    val task: LoadState<Task> = LoadState.Loading,
    val me: UserNo? = null,
    val comment: String = "",
    val sendingComment: Boolean = false,
    /** Complete, reopen or duplicate is running; the bottom bar button is disabled meanwhile. */
    val busy: Boolean = false,
    val confirmingDelete: Boolean = false,
) {
    val canSendComment: Boolean get() = comment.isNotBlank() && !sendingComment
}

sealed interface TaskDetailAction {
    data object ToggleDone : TaskDetailAction
    data object Edit : TaskDetailAction
    data class Duplicate(val copyTitle: String) : TaskDetailAction
    data object AskDelete : TaskDetailAction
    data object CancelDelete : TaskDetailAction
    data object ConfirmDelete : TaskDetailAction
    data class CommentChanged(val text: String) : TaskDetailAction
    data object SendComment : TaskDetailAction
    data object OpenLinkedItem : TaskDetailAction
    data object Retry : TaskDetailAction
}

sealed interface TaskDetailEffect {
    data class Navigate(val key: NavKey) : TaskDetailEffect
    data object Deleted : TaskDetailEffect
    data class Duplicated(val copyId: String) : TaskDetailEffect
    data class Message(val message: TaskMessage) : TaskDetailEffect
    data class Failed(val error: DataError) : TaskDetailEffect
}

enum class TaskMessage { Completed, Reopened }
