package com.edmsplus.mobile.core.navigation

import kotlinx.coroutines.flow.StateFlow

/**
 * Bridge between the lock screen (feature:auth) and the shell. The shell owns the state and decides when
 * to lock (cold start, five minutes in the background); the lock screen calls [unlock] after a successful
 * biometric or PIN check. Bound in the shell's Koin module.
 */
interface AppLockController {
    val isLocked: StateFlow<Boolean>

    fun unlock()
}
