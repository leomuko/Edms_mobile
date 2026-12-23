package com.edmsplus.mobile.feature.settings.applock

data class AppLockUiState(
    val enabled: Boolean = false,
    /** Set when the phone cannot check the user; the screen shows why next to the switch. */
    val blocked: LockBlocked? = null,
    val checking: Boolean = false,
)

sealed interface AppLockAction {
    /** [promptTitle] and [promptSubtitle] are the words the system prompt shows. */
    data class Toggle(val turnOn: Boolean, val promptTitle: String, val promptSubtitle: String?) : AppLockAction
    data object Refresh : AppLockAction
}

sealed interface AppLockEffect {
    data class Result(val turnedOn: Boolean) : AppLockEffect
    data object TooManyAttempts : AppLockEffect
    data object CheckFailed : AppLockEffect
}
