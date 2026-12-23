package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.isAssignedTo
import com.edmsplus.mobile.core.datafake.store.isOverdue
import com.edmsplus.mobile.core.datafake.store.needsAction
import com.edmsplus.mobile.core.domain.NotificationId
import com.edmsplus.mobile.core.domain.home.BadgeCounts
import com.edmsplus.mobile.core.domain.home.BadgeRepository
import com.edmsplus.mobile.core.domain.home.HomeCounters
import com.edmsplus.mobile.core.domain.home.HomeRepository
import com.edmsplus.mobile.core.domain.home.NeedsActionKind
import com.edmsplus.mobile.core.domain.home.NeedsActionList
import com.edmsplus.mobile.core.domain.notifications.Notification
import com.edmsplus.mobile.core.domain.notifications.NotificationRepository
import com.edmsplus.mobile.core.domain.tasks.Task
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.Flow

internal class FakeNotificationRepository(private val store: FakeStore) : NotificationRepository {
    override fun notifications(): Flow<LoadState<List<Notification>>> = store.observe(empty = emptyList()) { w -> w.ws.notifications.sortedByDescending { it.at } }

    override fun unreadCount(): Flow<Int> = store.watch(0) { w -> w.ws.notifications.count { !it.read } }

    private fun set(id: NotificationId, read: Boolean): DataResult<Unit> {
        if (store.world.value.ws.notifications.none { it.id == id }) return DataResult.Failure(DataError.NotFound)
        store.updateWs { it.copy(notifications = it.notifications.map { n -> if (n.id == id) n.copy(read = read) else n }) }
        return DataResult.Success(Unit)
    }

    override suspend fun markRead(id: NotificationId): DataResult<Unit> = store.act { set(id, true) }

    override suspend fun markUnread(id: NotificationId): DataResult<Unit> = store.act { set(id, false) }

    override suspend fun markAllRead(): DataResult<Unit> = store.act {
        store.updateWs { it.copy(notifications = it.notifications.map { n -> n.copy(read = true) }) }
        DataResult.Success(Unit)
    }
}

internal class FakeHomeRepository(private val store: FakeStore) : HomeRepository {
    override fun needsAction(kind: NeedsActionKind?, limit: Int?): Flow<LoadState<NeedsActionList>> {
        val none = NeedsActionList(emptyList(), 0, NeedsActionKind.entries.associateWith { 0 })
        return store.observe(empty = none) { w ->
            val all = w.needsAction(store.now(), store.startOfToday())
            val filtered = all.filter { kind == null || it.kind == kind }
            NeedsActionList(filtered.let { if (limit != null) it.take(limit) else it }, all.size, NeedsActionKind.entries.associateWith { k -> all.count { it.kind == k } })
        }
    }

    override fun counters(): Flow<LoadState<HomeCounters>> = store.observe(empty = HomeCounters(0, 0, 0, 0)) { w ->
        val me = w.me?.userNo ?: return@observe HomeCounters(0, 0, 0, 0)
        val now = store.now()
        val today = store.startOfToday()
        val items = w.needsAction(now, today)
        val myTasks = w.ws.tasks.filter { it.isAssignedTo(me) && !it.isDone }
        HomeCounters(
            approvals = items.count { it.kind == NeedsActionKind.WORKFLOW },
            unreadMemos = w.ws.memos.count { it.isUnread },
            tasksToday = myTasks.count { t -> !t.isOverdue(now, today) && t.dueAt?.let { it >= today && it < today + 1.days } == true },
            overdue = myTasks.count { it.isOverdue(now, today) },
        )
    }

    override fun todaysTasks(limit: Int): Flow<LoadState<List<Task>>> = store.observe(empty = emptyList()) { w ->
        val me = w.me?.userNo ?: return@observe emptyList()
        val tomorrow = store.startOfToday() + 1.days
        w.ws.tasks.filter { it.isAssignedTo(me) && !it.isDone && it.dueAt?.let { d -> d < tomorrow } == true }.sortedBy { it.dueAt }.take(limit)
    }
}

internal class FakeBadgeRepository(private val store: FakeStore) : BadgeRepository {
    private val none = BadgeCounts(0, 0, 0, 0, 0, 0, 0, 0)

    override fun counts(): Flow<BadgeCounts> = store.watch(none) { w ->
        val items = w.needsAction(store.now(), store.startOfToday())
        val memos = w.ws.memos.count { it.isUnread }
        val letters = w.ws.letters.count { it.isUnread }
        val circulars = w.ws.circulars.count { it.isUnread }
        BadgeCounts(
            home = items.size,
            inbox = memos + letters + circulars,
            unreadMemos = memos,
            unreadLetters = letters,
            unreadCirculars = circulars,
            notifications = w.ws.notifications.count { !it.read },
            messages = w.ws.conversations.sumOf { it.unreadCount },
            workflowsAwaiting = items.count { it.kind == NeedsActionKind.WORKFLOW },
        )
    }
}
