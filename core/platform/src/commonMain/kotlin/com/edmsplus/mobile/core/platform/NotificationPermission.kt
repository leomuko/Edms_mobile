package com.edmsplus.mobile.core.platform

import androidx.compose.runtime.Composable

enum class NotificationPermissionStatus {
    Granted,
    /** Never asked: the system dialog can be shown. */
    NotAsked,
    /** Refused once: the dialog can be shown one more time. */
    Denied,
    /** Refused for good or switched off: only system settings can change it. */
    Blocked,
    /** Not supported on this platform yet. */
    Unavailable,
}

interface NotificationPermission {
    /** Observable in composition; refreshed when the app resumes (e.g. back from settings). */
    val status: NotificationPermissionStatus
    /** Shows the system dialog when possible; returns the resulting status. */
    suspend fun request(): NotificationPermissionStatus
    fun openSettings()
}

@Composable
expect fun rememberNotificationPermission(): NotificationPermission
