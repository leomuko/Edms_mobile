package com.edmsplus.mobile.feature.tasks.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.updatedWith
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.communications.MemoRepository
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.domain.tasks.TaskRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext

class TaskEditViewModel(
    private val args: TaskEditArgs,
    private val tasks: TaskRepository,
    private val memos: MemoRepository,
    private val directory: DirectoryRepository,
    session: SessionRepository,
    private val zone: TimeZone = TimeZoneContext.System.currentTimeZone(),
) : ViewModel() {
    private val _state = MutableStateFlow(TaskEditUiState(isEdit = args.taskId != null))
    val state = _state.asStateFlow()
    private val _effects = Channel<TaskEditEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var loadingPeople: Job? = null

    init {
        loadPeople()
        viewModelScope.launch {
            session.session.collect { s ->
                // A new task with nobody picked belongs to the user, so show that rather than an empty list.
                val me = (s as? Session.Active)?.user?.userNo ?: return@collect
                if (args.taskId == null && _state.value.form.assignees.isEmpty() && !_state.value.hasChanges) {
                    seed(_state.value.form.copy(assignees = listOf(me)))
                }
            }
        }
        load()
    }

    private fun loadPeople() {
        loadingPeople?.cancel()
        _state.update { it.copy(people = LoadState.Loading) }
        loadingPeople = viewModelScope.launch {
            directory.people().collect { result -> _state.update { it.copy(people = it.people.updatedWith(result)) } }
        }
    }

    private fun load() {
        _state.update { it.copy(load = LoadState.Loading) }
        viewModelScope.launch {
            when {
                args.taskId != null -> loadExisting(TaskId(args.taskId))
                args.fromMemoId != null -> loadFromMemo(MemoId(args.fromMemoId))
                else -> {
                    val due = args.dueDate?.let(::parseDate)?.let { TaskFormRules.dueOnDate(it, zone) }
                    seed(_state.value.form.copy(dueAt = due))
                    _state.update { it.copy(load = LoadState.Content(Unit)) }
                }
            }
        }
    }

    private suspend fun loadExisting(id: TaskId) {
        when (val result = tasks.task(id).first { it !is LoadState.Loading }) {
            is LoadState.Content -> {
                seed(result.value.toForm())
                _state.update { it.copy(load = LoadState.Content(Unit)) }
            }
            is LoadState.Failed -> _state.update { it.copy(load = result) }
            LoadState.Loading -> Unit
        }
    }

    private suspend fun loadFromMemo(id: MemoId) {
        when (val result = memos.memo(id).first { it !is LoadState.Loading }) {
            is LoadState.Content -> {
                val me = _state.value.form.assignees
                seed(TaskFormRules.fromMemo(result.value).copy(assignees = me))
                _state.update { it.copy(load = LoadState.Content(Unit)) }
            }
            is LoadState.Failed -> _state.update { it.copy(load = result) }
            LoadState.Loading -> Unit
        }
    }

    /** Sets the form and the baseline "unsaved changes" is measured against. */
    private fun seed(form: TaskForm) = _state.update { it.copy(form = form, initial = form) }

    fun onAction(action: TaskEditAction) {
        when (action) {
            is TaskEditAction.TitleChanged -> edit { it.copy(title = action.value) }
            is TaskEditAction.DescriptionChanged -> edit { it.copy(description = action.value) }
            is TaskEditAction.StartChanged -> edit { it.copy(startAt = action.value) }
            is TaskEditAction.DueChanged -> edit { it.copy(dueAt = action.value) }
            is TaskEditAction.AllDayChanged -> edit { TaskFormRules.withAllDay(it, action.value, zone) }
            is TaskEditAction.PriorityChanged -> edit { it.copy(priority = action.value) }
            is TaskEditAction.AssigneesChanged -> edit { it.copy(assignees = action.userNos.map(::UserNo)) }
            is TaskEditAction.PickAssignees -> _state.update { it.copy(pickingAssignees = action.show) }
            TaskEditAction.RetryPeople -> loadPeople()
            TaskEditAction.Save -> save()
            TaskEditAction.Back -> if (_state.value.hasChanges && !_state.value.saving) {
                _state.update { it.copy(confirmingDiscard = true) }
            } else {
                send(TaskEditEffect.Close)
            }
            TaskEditAction.ConfirmDiscard -> {
                _state.update { it.copy(confirmingDiscard = false) }
                send(TaskEditEffect.Close)
            }
            TaskEditAction.KeepEditing -> _state.update { it.copy(confirmingDiscard = false) }
            TaskEditAction.Retry -> load()
        }
    }

    /** Validates live once an error has been shown, so the message clears as soon as the field is fixed. */
    private fun edit(change: (TaskForm) -> TaskForm) = _state.update {
        val form = change(it.form)
        it.copy(form = form, errors = if (it.showErrors) TaskFormRules.validate(form) else it.errors)
    }

    private fun save() {
        val current = _state.value
        if (current.saving) return
        val errors = TaskFormRules.validate(current.form)
        if (errors.any) {
            _state.update { it.copy(errors = errors, showErrors = true) }
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val draft = current.form.toDraft()
            val result = if (args.taskId != null) tasks.update(TaskId(args.taskId), draft) else tasks.create(draft)
            when (result) {
                is DataResult.Success -> {
                    // Stays "saving" until the screen closes, so a second tap cannot save twice.
                    // Nothing is left to lose, so leaving must not ask about discarding.
                    _state.update { it.copy(initial = it.form) }
                    send(TaskEditEffect.Saved(created = args.taskId == null))
                }
                is DataResult.Failure -> {
                    _state.update { it.copy(saving = false) }
                    onSaveFailed(result.error)
                }
            }
        }
    }

    private fun onSaveFailed(error: DataError) {
        if (error is DataError.Validation) {
            _state.update {
                it.copy(
                    showErrors = true,
                    errors = TaskFormErrors(
                        title = if ("title" in error.fields) TitleError.Required else null,
                        due = if ("dueAt" in error.fields) DueError.BeforeStart else null,
                    ),
                )
            }
        } else {
            send(TaskEditEffect.Failed(error))
        }
    }

    private fun send(effect: TaskEditEffect) {
        _effects.trySend(effect)
    }

    private fun parseDate(text: String): LocalDate? = LocalDate.Formats.ISO.parseOrNull(text)
}

private fun Task.toForm() = TaskForm(
    title = title,
    description = description,
    assignees = assignees.map { it.userNo },
    startAt = startAt,
    dueAt = dueAt,
    allDay = allDay,
    priority = priority,
    linkedItem = linkedItem,
)
