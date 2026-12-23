package com.edmsplus.mobile.feature.home.notifications

import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.notifications.Notification
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime

internal enum class NotificationTab { All, Unread }

internal enum class DayGroup { Today, Yesterday, Earlier }

internal data class NotificationSection(val group: DayGroup, val items: List<Notification>)

internal data class NotificationsUiState(
    val tab: NotificationTab = NotificationTab.All,
    val notifications: LoadState<List<Notification>> = LoadState.Loading,
    /** Where the day boundaries fall; set by the view model from its clock. */
    val now: Instant = Instant.fromEpochSeconds(0),
    val zone: TimeZone = TimeZone.UTC,
) {
    private val all: List<Notification> get() = (notifications as? LoadState.Content)?.value.orEmpty()
    val unreadCount: Int get() = all.count { !it.read }

    /** Items of the selected tab, grouped by day, newest first within each group. */
    val sections: List<NotificationSection>
        get() = all.filter { tab == NotificationTab.All || !it.read }.groupedByDay(now, zone)
}

internal fun List<Notification>.groupedByDay(now: Instant, zone: TimeZone): List<NotificationSection> {
    val today = now.toLocalDateTime(zone).date
    return sortedByDescending { it.at }
        .groupBy { notification ->
            when (notification.at.toLocalDateTime(zone).date.daysUntil(today)) {
                0 -> DayGroup.Today
                1 -> DayGroup.Yesterday
                else -> DayGroup.Earlier
            }
        }
        .let { byGroup -> DayGroup.entries.mapNotNull { group -> byGroup[group]?.let { NotificationSection(group, it) } } }
}

internal sealed interface NotificationsAction {
    data class SelectTab(val tab: NotificationTab) : NotificationsAction
    data class Open(val notification: Notification) : NotificationsAction
    data class ToggleRead(val notification: Notification) : NotificationsAction
    data object MarkAllRead : NotificationsAction
    data object Retry : NotificationsAction
    data object Back : NotificationsAction
}

internal sealed interface NotificationsEffect {
    data class Open(val key: NavKey) : NotificationsEffect
    data class Failed(val error: DataError) : NotificationsEffect
    data object AllMarkedRead : NotificationsEffect
    data object Back : NotificationsEffect
}
