package com.edmsplus.mobile.feature.home.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.home.HomeRepository
import com.edmsplus.mobile.core.domain.notifications.NotificationRepository
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.tasks.TaskRepository
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import com.edmsplus.mobile.core.navigation.DocumentsRoot
import com.edmsplus.mobile.core.navigation.FileDetail
import com.edmsplus.mobile.core.navigation.InboxFilter
import com.edmsplus.mobile.core.navigation.InboxRoot
import com.edmsplus.mobile.core.navigation.InboxSegment
import com.edmsplus.mobile.core.navigation.NeedsAction
import com.edmsplus.mobile.core.navigation.NewMemo
import com.edmsplus.mobile.core.navigation.Notifications
import com.edmsplus.mobile.core.navigation.Profile
import com.edmsplus.mobile.core.navigation.ScanDocument
import com.edmsplus.mobile.core.navigation.Tab
import com.edmsplus.mobile.core.navigation.TaskDetail
import com.edmsplus.mobile.core.navigation.TaskEdit
import com.edmsplus.mobile.core.navigation.Upload
import com.edmsplus.mobile.core.navigation.WebSignInRequest as WebSignInRequestKey
import com.edmsplus.mobile.core.navigation.WorkFilter
import com.edmsplus.mobile.core.navigation.WorkPane
import com.edmsplus.mobile.core.navigation.WorkRoot
import com.edmsplus.mobile.core.ui.toNavKey
import com.edmsplus.mobile.feature.home.common.replacedBy
import kotlin.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

/**
 * Home sections load, fail and retry on their own. Every section is a live flow, so completing a task
 * here, or acting on an item in another tab, updates the counters and lists without a refresh.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class HomeViewModel(
    session: SessionRepository,
    private val home: HomeRepository,
    private val tasks: TaskRepository,
    documents: DocumentsRepository,
    notifications: NotificationRepository,
    webSignIn: WebSignInRepository,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZoneContext.System.currentTimeZone() },
) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val _effects = Channel<HomeEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val keys = HomeSection.entries.associateWith { MutableStateFlow(0) }
    private val awaitingRefresh = mutableSetOf<HomeSection>()

    init {
        updateClock()
        session.session.onEach { current ->
            (current as? Session.Active)?.let { active ->
                _state.update {
                    it.copy(
                        firstName = active.user.firstName,
                        fullName = active.user.name,
                        avatarColorKey = active.user.avatarSeed.toString(),
                        workspaceName = active.workspace.name,
                    )
                }
            }
        }.launchIn(viewModelScope)

        observe(HomeSection.NeedsAction, { home.needsAction(limit = NEEDS_ACTION_LIMIT) }) { s, v -> s.copy(needsAction = s.needsAction.replacedBy(v)) }
        observe(HomeSection.Counters, home::counters) { s, v -> s.copy(counters = s.counters.replacedBy(v)) }
        observe(HomeSection.Tasks, { home.todaysTasks(TASK_LIMIT) }) { s, v -> s.copy(tasks = s.tasks.replacedBy(v)) }
        observe(HomeSection.RecentFiles, { documents.recentFiles(RECENT_LIMIT) }) { s, v -> s.copy(recentFiles = s.recentFiles.replacedBy(v)) }

        notifications.unreadCount().onEach { count -> _state.update { it.copy(unreadNotifications = count) } }.launchIn(viewModelScope)
        webSignIn.pendingRequest().onEach { request -> _state.update { it.copy(webSignIn = request) } }.launchIn(viewModelScope)
    }

    fun onAction(action: HomeAction) {
        when (action) {
            HomeAction.Resumed -> updateClock()
            HomeAction.Refresh -> refresh()
            is HomeAction.Retry -> retry(action.section)
            HomeAction.OpenNotifications -> open(Notifications)
            HomeAction.OpenProfile -> open(Profile)
            is HomeAction.OpenWebSignIn -> open(WebSignInRequestKey(action.request.id.value))
            HomeAction.SeeAllNeedsAction -> open(NeedsAction)
            is HomeAction.OpenNeedsAction -> open(action.item.target.toNavKey())
            is HomeAction.OpenCounter -> openCounter(action.counter)
            is HomeAction.OpenTask -> open(TaskDetail(action.task.id.value))
            is HomeAction.CompleteTask -> complete(action)
            is HomeAction.UndoComplete -> undo(action)
            is HomeAction.QuickActionClicked -> open(action.action.destination())
            is HomeAction.OpenFile -> open(FileDetail(action.file.id.value))
            HomeAction.SeeAllFiles -> _effects.trySend(HomeEffect.OpenInTab(Tab.Documents, DocumentsRoot))
        }
    }

    private fun <T> observe(
        section: HomeSection,
        source: () -> Flow<LoadState<T>>,
        apply: (HomeUiState, LoadState<T>) -> HomeUiState,
    ) {
        keys.getValue(section).flatMapLatest { source() }
            .onEach { loaded ->
                _state.update { current ->
                    var next = apply(current, loaded)
                    if (loaded !is LoadState.Loading && awaitingRefresh.remove(section) && awaitingRefresh.isEmpty()) {
                        next = next.copy(refreshing = false)
                    }
                    next
                }
            }
            .launchIn(viewModelScope)
    }

    private fun retry(section: HomeSection) {
        val summary = setOf(HomeSection.NeedsAction, HomeSection.Counters)
        val sections = if (section in summary && _state.value.summaryError != null) summary else setOf(section)
        sections.forEach { key -> keys.getValue(key).update { it + 1 } }
    }

    private fun refresh() {
        if (_state.value.refreshing) return
        updateClock()
        awaitingRefresh += HomeSection.entries
        _state.update { it.copy(refreshing = true) }
        keys.values.forEach { key -> key.update { it + 1 } }
    }

    private fun updateClock() {
        val now = clock.now()
        val zone = timeZone()
        val local = now.toLocalDateTime(zone)
        _state.update { it.copy(period = greetingFor(local.hour), today = local.date, now = now, zone = zone) }
    }

    private fun open(key: NavKey) {
        _effects.trySend(HomeEffect.Open(key))
    }

    private fun openCounter(counter: Counter) {
        val effect = when (counter) {
            Counter.Approvals -> HomeEffect.OpenInTab(Tab.Work, WorkRoot(WorkPane.Workflows, WorkFilter.MyAction))
            Counter.UnreadMemos -> HomeEffect.OpenInTab(Tab.Inbox, InboxRoot(InboxSegment.Memos, InboxFilter.Unread))
            Counter.TasksToday -> HomeEffect.OpenInTab(Tab.Work, WorkRoot(WorkPane.Tasks, WorkFilter.DueToday))
            Counter.Overdue -> HomeEffect.OpenInTab(Tab.Work, WorkRoot(WorkPane.Tasks, WorkFilter.Overdue))
        }
        _effects.trySend(effect)
    }

    private fun QuickAction.destination() = when (this) {
        QuickAction.Upload -> Upload()
        QuickAction.Scan -> ScanDocument()
        QuickAction.NewMemo -> NewMemo()
        QuickAction.NewTask -> TaskEdit()
    }

    private fun complete(action: HomeAction.CompleteTask) {
        val task = action.task
        if (task.id in _state.value.completingTasks) return
        _state.update { it.copy(completingTasks = it.completingTasks + task.id) }
        viewModelScope.launch {
            val result = tasks.complete(task.id)
            _state.update { it.copy(completingTasks = it.completingTasks - task.id) }
            when (result) {
                is DataResult.Success -> _effects.send(HomeEffect.TaskCompleted(task.id))
                is DataResult.Failure -> _effects.send(HomeEffect.Failed(result.error))
            }
        }
    }

    private fun undo(action: HomeAction.UndoComplete) {
        viewModelScope.launch {
            when (val result = tasks.reopen(action.taskId)) {
                is DataResult.Success -> _effects.send(HomeEffect.TaskReopened)
                is DataResult.Failure -> _effects.send(HomeEffect.Failed(result.error))
            }
        }
    }

    companion object {
        const val NEEDS_ACTION_LIMIT = 5
        const val TASK_LIMIT = 4
        const val RECENT_LIMIT = 5

        private const val NOON = 12
        private const val EVENING_START = 17

        fun greetingFor(hour: Int): GreetingPeriod = when {
            hour < NOON -> GreetingPeriod.Morning
            hour < EVENING_START -> GreetingPeriod.Afternoon
            else -> GreetingPeriod.Evening
        }
    }
}
