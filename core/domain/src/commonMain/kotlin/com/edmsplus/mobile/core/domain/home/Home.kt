package com.edmsplus.mobile.core.domain.home

import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.tasks.Task
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

enum class NeedsActionKind { WORKFLOW, MEMO, LETTER, CIRCULAR }

/** The verb on the row. */
enum class ActionRequired { APPROVE, SIGN, ACKNOWLEDGE, REPLY }

enum class ActionBucket { OVERDUE, TODAY, LATER }

data class NeedsActionItem(
    /** Unique across kinds, safe as a list key. */
    val key: String,
    val kind: NeedsActionKind,
    val title: String,
    val fromName: String,
    val department: String,
    val dueAt: Instant?,
    val required: ActionRequired,
    val bucket: ActionBucket,
    val target: ItemTarget,
)

/**
 * [items] are ordered overdue first, then soonest due, then items without a due time; at most `limit` of them.
 * [total] and [countsByKind] ignore the limit and the kind filter.
 */
data class NeedsActionList(val items: List<NeedsActionItem>, val total: Int, val countsByKind: Map<NeedsActionKind, Int>)

/**
 * [approvals] workflows awaiting the user; [unreadMemos] unread inbox memos; [tasksToday] and [overdue]
 * count open tasks assigned to the user, each task in only one of them, like `TaskSummary`.
 */
data class HomeCounters(val approvals: Int, val unreadMemos: Int, val tasksToday: Int, val overdue: Int)

/** Each flow loads and fails on its own so Home sections are independent. */
interface HomeRepository {
    fun needsAction(kind: NeedsActionKind? = null, limit: Int? = null): Flow<LoadState<NeedsActionList>>

    fun counters(): Flow<LoadState<HomeCounters>>

    /** Open tasks assigned to the user due today or earlier, soonest first. Complete one with `TaskRepository.complete`. */
    fun todaysTasks(limit: Int = 4): Flow<LoadState<List<Task>>>
}

/** Numbers for tab and bell badges. Zero when nothing is unread. */
data class BadgeCounts(
    /** Items that need the user's action (Home tab). */
    val home: Int,
    /** Unread memos, letters and circulars (Inbox tab). */
    val inbox: Int,
    val unreadMemos: Int,
    val unreadLetters: Int,
    val unreadCirculars: Int,
    /** Bell. */
    val notifications: Int,
    /** Unread chat messages (top bar icon in Inbox). */
    val messages: Int,
    /** Workflows awaiting the user (Work tab). */
    val workflowsAwaiting: Int,
)

interface BadgeRepository {
    fun counts(): Flow<BadgeCounts>
}
