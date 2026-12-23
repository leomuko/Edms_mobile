package com.edmsplus.mobile.core.domain.notifications

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.NotificationId
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

enum class NotificationKind { APPROVAL, WORKFLOW_UPDATE, MEMO, LETTER, CIRCULAR, TASK, MENTION, MEETING, WEB_SIGN_IN, SYSTEM }

data class Notification(
    val id: NotificationId,
    val kind: NotificationKind,
    val title: String,
    val body: String,
    val at: Instant,
    val read: Boolean,
    /** Where tapping leads; null for plain information. */
    val target: ItemTarget?,
)

interface NotificationRepository {
    /** Newest first. */
    fun notifications(): Flow<LoadState<List<Notification>>>

    fun unreadCount(): Flow<Int>

    suspend fun markRead(id: NotificationId): DataResult<Unit>

    suspend fun markUnread(id: NotificationId): DataResult<Unit>

    suspend fun markAllRead(): DataResult<Unit>
}
