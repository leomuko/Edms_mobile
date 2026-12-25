package com.edmsplus.mobile.feature.tasks.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.tasks.TaskRepository
import com.edmsplus.mobile.core.domain.tasks.TaskView
import com.edmsplus.mobile.core.navigation.TaskDetail
import com.edmsplus.mobile.core.navigation.TaskEdit
import kotlin.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

class TasksViewModel(
    private val tasks: TaskRepository,
    session: SessionRepository,
    private val clock: Clock = Clock.System,
    private val zone: TimeZone = TimeZoneContext.System.currentTimeZone(),
) : ViewModel() {
    private val _state = MutableStateFlow(initialState())
    val state = _state.asStateFlow()
    private val _effects = Channel<TasksEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()
    private val retry = MutableStateFlow(0)

    private fun initialState(): TasksUiState {
        val now = clock.now()
        val today = now.toLocalDateTime(zone).date
        return TasksUiState(now = now, today = today, monthYear = today.year, monthNumber = today.month.number)
    }

    init {
        viewModelScope.launch {
            session.session.collect { s ->
                _state.update { it.copy(me = (s as? Session.Active)?.user?.userNo) }
            }
        }
        observeTasks()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeTasks() {
        val query = combine(
            _state.map { if (it.mode == TasksMode.Month) TaskView.ALL else it.view }.distinctUntilChanged(),
            _state.map { it.assignment }.distinctUntilChanged(),
            // The month has no search field, so a search left in the list must not hide tasks there.
            _state.map { if (it.mode == TasksMode.Month) "" else it.query.trim() }.distinctUntilChanged(),
            retry,
        ) { view, assignment, text, _ -> TaskQuery(view, assignment, text) }
        viewModelScope.launch {
            query.flatMapLatest { asked -> tasks.tasks(asked.view, asked.assignment, asked.text).map { asked to it } }
                .collect { (asked, result) ->
                    // Keep the old list on screen while the next one loads, so typing never flashes a skeleton.
                    _state.update { current ->
                        if (result is LoadState.Loading && current.tasks is LoadState.Content) current
                        else current.copy(tasks = result, shownQuery = asked, now = clock.now())
                    }
                }
        }
    }

    fun onAction(action: TasksAction) {
        when (action) {
            is TasksAction.SelectView -> _state.update { it.copy(view = action.view) }
            is TasksAction.ChangeQuery -> _state.update { it.copy(query = action.query) }
            is TasksAction.SelectMode -> _state.update {
                it.copy(mode = action.mode, selectedDate = if (action.mode == TasksMode.Month) it.selectedDate ?: it.today else null)
            }
            is TasksAction.SelectGrouping -> _state.update { it.copy(grouping = action.grouping) }
            is TasksAction.SelectAssignment -> _state.update { it.copy(assignment = action.assignment) }
            is TasksAction.SetViewSheet -> _state.update { it.copy(showViewSheet = action.visible) }
            is TasksAction.Complete -> complete(action.task.id, action.task.title)
            is TasksAction.Undo -> undo(action.taskId)
            is TasksAction.OpenTask -> send(TasksEffect.Navigate(TaskDetail(action.taskId.value)))
            TasksAction.NewTask -> send(TasksEffect.Navigate(TaskEdit()))
            TasksAction.Retry -> {
                _state.update { it.copy(tasks = LoadState.Loading) }
                retry.update { it + 1 }
            }
            TasksAction.Resumed -> resume()
            TasksAction.PreviousMonth -> moveMonth(-1)
            TasksAction.NextMonth -> moveMonth(1)
            TasksAction.ThisMonth -> _state.update {
                it.copy(monthYear = it.today.year, monthNumber = it.today.month.number, selectedDate = it.today)
            }
            is TasksAction.SelectDate -> _state.update { it.copy(selectedDate = action.date) }
            is TasksAction.AddForDate -> send(TasksEffect.Navigate(TaskEdit(dueDate = action.date.toString())))
        }
    }

    /** The new month selects today when it is the current one, otherwise its first day. */
    private fun moveMonth(delta: Int) = _state.update {
        val first = LocalDate(it.monthYear, it.monthNumber, 1).plus(delta, DateTimeUnit.MONTH)
        val isCurrent = first.year == it.today.year && first.month == it.today.month
        it.copy(monthYear = first.year, monthNumber = first.month.number, selectedDate = if (isCurrent) it.today else first)
    }

    /** The app may have been in the background past midnight or past a due time. */
    private fun resume() {
        val now = clock.now()
        val today = now.toLocalDateTime(zone).date
        val dayChanged = today != _state.value.today
        _state.update {
            // A selection that meant "today" follows the date; a day the user picked stays.
            if (dayChanged && it.selectedDate == it.today) {
                it.copy(now = now, today = today, selectedDate = today, monthYear = today.year, monthNumber = today.month.number)
            } else {
                it.copy(now = now, today = today)
            }
        }
        // "Due today" is counted by the repository, so ask again on a new day.
        if (dayChanged) retry.update { it + 1 }
    }

    private fun complete(id: TaskId, title: String) {
        if (id in _state.value.completing) return
        _state.update { it.copy(completing = it.completing + id) }
        viewModelScope.launch {
            when (val result = tasks.complete(id)) {
                is DataResult.Success -> send(TasksEffect.Completed(id, title))
                is DataResult.Failure -> send(TasksEffect.Failed(result.error))
            }
            _state.update { it.copy(completing = it.completing - id) }
        }
    }

    private fun undo(id: TaskId) {
        viewModelScope.launch {
            when (val result = tasks.reopen(id)) {
                is DataResult.Success -> Unit
                is DataResult.Failure -> send(TasksEffect.Failed(result.error))
            }
        }
    }

    private fun send(effect: TasksEffect) {
        _effects.trySend(effect)
    }
}
