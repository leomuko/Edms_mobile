package com.edmsplus.mobile.feature.auth.lock

internal enum class LockProblem { Failed, LockedOut, Unavailable }

internal data class AppLockUiState(
    val authenticating: Boolean = false,
    val problem: LockProblem? = null,
    val signingOut: Boolean = false,
)

internal sealed interface AppLockAction {
    data object Unlock : AppLockAction
    data object SignInWithPassword : AppLockAction
}
