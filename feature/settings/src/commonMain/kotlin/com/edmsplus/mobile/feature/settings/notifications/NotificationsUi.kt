package com.edmsplus.mobile.feature.settings.notifications

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.profile.NotificationCategory
import com.edmsplus.mobile.core.domain.profile.NotificationPreferences
import kotlinx.datetime.LocalTime

data class NotificationsUiState(val prefs: LoadState<NotificationPreferences> = LoadState.Loading)

sealed interface NotificationsAction {
    data class SetPush(val enabled: Boolean) : NotificationsAction
    data class SetCategory(val category: NotificationCategory, val enabled: Boolean) : NotificationsAction
    data class SetQuietHoursEnabled(val enabled: Boolean) : NotificationsAction
    data class SetQuietStart(val time: LocalTime) : NotificationsAction
    data class SetQuietEnd(val time: LocalTime) : NotificationsAction
    data object Retry : NotificationsAction
}

sealed interface NotificationsEffect {
    data object QuietTimesMustDiffer : NotificationsEffect
    data class Failed(val error: DataError) : NotificationsEffect
}
