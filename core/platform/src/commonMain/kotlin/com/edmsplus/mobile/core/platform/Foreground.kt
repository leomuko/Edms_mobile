package com.edmsplus.mobile.core.platform

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.StateFlow

interface AppForegroundObserver {
    /** True while any screen of the app is visible. */
    val isForeground: StateFlow<Boolean>
}

/**
 * Decides whether the app lock must show after the app returns to the foreground.
 * Uses the wall clock on purpose: monotonic clocks stop while the phone sleeps, which would keep
 * the app unlocked after hours in a pocket. A clock set backwards locks (fail closed).
 */
class LockTimeout(
    private val timeout: Duration = 5.minutes,
    private val now: () -> Instant = { Clock.System.now() },
) {
    private var backgroundedAt: Instant? = null

    /** Safe to call repeatedly; only the first call after foregrounding counts. */
    fun onBackgrounded() {
        if (backgroundedAt == null) backgroundedAt = now()
    }

    /** True when the app was away for at least the timeout. Always false if it was never backgrounded. */
    fun onForegrounded(): Boolean {
        val since = backgroundedAt ?: return false
        backgroundedAt = null
        val away = now() - since
        return away < Duration.ZERO || away >= timeout
    }
}
