package com.edmsplus.mobile.core.platform

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class LockTimeoutTest {
    private var now = Instant.fromEpochSeconds(1_000_000)
    private val timeout = LockTimeout(5.minutes) { now }

    @Test fun staysUnlockedBeforeTimeout() {
        timeout.onBackgrounded()
        now += 4.minutes + 59.seconds
        assertFalse(timeout.onForegrounded())
    }

    @Test fun locksAtTimeout() {
        timeout.onBackgrounded()
        now += 5.minutes
        assertTrue(timeout.onForegrounded())
    }

    @Test fun neverBackgroundedDoesNotLock() {
        assertFalse(timeout.onForegrounded())
    }

    @Test fun repeatedBackgroundCallsKeepTheFirstTime() {
        timeout.onBackgrounded()
        now += 3.minutes
        timeout.onBackgrounded()
        now += 3.minutes
        assertTrue(timeout.onForegrounded())
    }

    @Test fun clockSetBackwardsLocks() {
        timeout.onBackgrounded()
        now -= 1.minutes
        assertTrue(timeout.onForegrounded())
    }

    @Test fun eachAwayPeriodIsMeasuredAlone() {
        timeout.onBackgrounded()
        now += 6.minutes
        timeout.onForegrounded()
        timeout.onBackgrounded()
        now += 1.minutes
        assertFalse(timeout.onForegrounded())
    }
}
