package com.edmsplus.mobile.feature.home.home

import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.home.HomeCounters
import com.edmsplus.mobile.core.domain.home.NeedsActionItem
import com.edmsplus.mobile.core.domain.home.NeedsActionList
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.domain.websignin.WebSignInRequest
import com.edmsplus.mobile.core.navigation.Tab
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

internal enum class GreetingPeriod { Morning, Afternoon, Evening }

internal enum class HomeSection { NeedsAction, Counters, Tasks, RecentFiles }

internal data class HomeUiState(
    val firstName: String = "",
    val fullName: String = "",
    val avatarColorKey: String = "",
    val workspaceName: String = "",
    val period: GreetingPeriod = GreetingPeriod.Morning,
    val today: LocalDate? = null,
    /** The moment deadlines are judged against; refreshed once a minute while Home is visible. */
    val now: Instant = Instant.fromEpochSeconds(0),
    val zone: TimeZone = TimeZone.UTC,
    val unreadNotifications: Int = 0,
    val webSignIn: WebSignInRequest? = null,
    val needsAction: LoadState<NeedsActionList> = LoadState.Loading,
    val counters: LoadState<HomeCounters> = LoadState.Loading,
    val tasks: LoadState<List<Task>> = LoadState.Loading,
    val recentFiles: LoadState<List<FileItem>> = LoadState.Loading,
    /** Tasks ticked and waiting for the repository, shown as checked at once. */
    val completingTasks: Set<TaskId> = emptySet(),
    val refreshing: Boolean = false,
) {
    /** Set when Needs your action and the counters failed the same way, so one message covers both. */
    val summaryError: DataError?
        get() = (needsAction as? LoadState.Failed)?.error?.takeIf { (counters as? LoadState.Failed)?.error == it }
}

internal enum class Counter { Approvals, UnreadMemos, TasksToday, Overdue }

internal enum class QuickAction { Upload, Scan, NewMemo, NewTask }

internal sealed interface HomeAction {
    /** Sent when the screen comes to the front and every minute after: the time has moved on. */
    data object Resumed : HomeAction
    data object Refresh : HomeAction
    data class Retry(val section: HomeSection) : HomeAction
    data object OpenNotifications : HomeAction
    data object OpenProfile : HomeAction
    data class OpenWebSignIn(val request: WebSignInRequest) : HomeAction
    data object SeeAllNeedsAction : HomeAction
    data class OpenNeedsAction(val item: NeedsActionItem) : HomeAction
    data class OpenCounter(val counter: Counter) : HomeAction
    data class OpenTask(val task: Task) : HomeAction
    data class CompleteTask(val task: Task) : HomeAction
    data class UndoComplete(val taskId: TaskId) : HomeAction
    data class QuickActionClicked(val action: QuickAction) : HomeAction
    data class OpenFile(val file: FileItem) : HomeAction
    data object SeeAllFiles : HomeAction
}

internal sealed interface HomeEffect {
    data class Open(val key: NavKey) : HomeEffect
    data class OpenInTab(val tab: Tab, val key: NavKey) : HomeEffect

    /** The task was completed; the snackbar offers Undo. */
    data class TaskCompleted(val taskId: TaskId) : HomeEffect
    data object TaskReopened : HomeEffect
    data class Failed(val error: DataError) : HomeEffect
}
