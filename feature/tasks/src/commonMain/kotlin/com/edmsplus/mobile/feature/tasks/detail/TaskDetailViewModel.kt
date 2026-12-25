package com.edmsplus.mobile.feature.tasks.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.domain.tasks.TaskDraft
import com.edmsplus.mobile.core.domain.tasks.TaskRepository
import com.edmsplus.mobile.core.navigation.TaskEdit
import com.edmsplus.mobile.core.ui.toNavKey
import com.edmsplus.mobile.feature.tasks.edit.TaskFormRules
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TaskDetailViewModel(
    private val taskId: String,
    private val tasks: TaskRepository,
    session: SessionRepository,
) : ViewModel() {
    private val id = TaskId(taskId)
    private val _state = MutableStateFlow(TaskDetailUiState())
    val state = _state.asStateFlow()
    private val _effects = Channel<TaskDetailEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()
    private val reload = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            session.session.collect { s -> _state.update { it.copy(me = (s as? Session.Active)?.user?.userNo) } }
        }
        viewModelScope.launch {
            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            reload.flatMapLatest { tasks.task(id) }.collect { result ->
                _state.update { it.copy(task = result) }
            }
        }
    }

    fun onAction(action: TaskDetailAction) {
        when (action) {
            TaskDetailAction.ToggleDone -> toggleDone()
            TaskDetailAction.Edit -> send(TaskDetailEffect.Navigate(TaskEdit(taskId = taskId)))
            is TaskDetailAction.Duplicate -> duplicate(action.copyTitle)
            TaskDetailAction.AskDelete -> _state.update { it.copy(confirmingDelete = true) }
            TaskDetailAction.CancelDelete -> _state.update { it.copy(confirmingDelete = false) }
            TaskDetailAction.ConfirmDelete -> delete()
            is TaskDetailAction.CommentChanged -> _state.update { it.copy(comment = action.text) }
            TaskDetailAction.SendComment -> sendComment()
            TaskDetailAction.OpenLinkedItem -> currentTask()?.linkedItem?.let {
                send(TaskDetailEffect.Navigate(it.target.toNavKey()))
            }
            TaskDetailAction.Retry -> {
                _state.update { it.copy(task = LoadState.Loading) }
                reload.update { it + 1 }
            }
        }
    }

    private fun currentTask(): Task? = (_state.value.task as? LoadState.Content)?.value

    private fun toggleDone() {
        val task = currentTask() ?: return
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val result = if (task.isDone) tasks.reopen(id) else tasks.complete(id)
            _state.update { it.copy(busy = false) }
            when (result) {
                is DataResult.Success -> send(
                    TaskDetailEffect.Message(if (task.isDone) TaskMessage.Reopened else TaskMessage.Completed),
                )
                is DataResult.Failure -> send(TaskDetailEffect.Failed(result.error))
            }
        }
    }

    private fun duplicate(copyTitle: String) {
        val task = currentTask() ?: return
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val draft = TaskDraft(
                title = TaskFormRules.fitTitle(copyTitle),
                description = task.description,
                assignees = task.assignees.map { it.userNo },
                startAt = task.startAt,
                dueAt = task.dueAt,
                allDay = task.allDay,
                priority = task.priority,
                linkedItem = task.linkedItem,
            )
            val result = tasks.create(draft)
            _state.update { it.copy(busy = false) }
            when (result) {
                is DataResult.Success -> send(TaskDetailEffect.Duplicated(result.value.id.value))
                is DataResult.Failure -> send(TaskDetailEffect.Failed(result.error))
            }
        }
    }

    private fun delete() {
        if (_state.value.busy) return
        _state.update { it.copy(confirmingDelete = false, busy = true) }
        viewModelScope.launch {
            val result = tasks.delete(id)
            _state.update { it.copy(busy = false) }
            when (result) {
                is DataResult.Success -> {
                    send(TaskDetailEffect.Deleted)
                }
                is DataResult.Failure -> send(TaskDetailEffect.Failed(result.error))
            }
        }
    }

    private fun sendComment() {
        val current = _state.value
        if (!current.canSendComment) return
        _state.update { it.copy(sendingComment = true) }
        viewModelScope.launch {
            when (val result = tasks.comment(id, current.comment.trim())) {
                is DataResult.Success -> _state.update { it.copy(sendingComment = false, comment = "") }
                is DataResult.Failure -> {
                    _state.update { it.copy(sendingComment = false) }
                    send(TaskDetailEffect.Failed(result.error))
                }
            }
        }
    }

    private fun send(effect: TaskDetailEffect) {
        _effects.trySend(effect)
    }
}
