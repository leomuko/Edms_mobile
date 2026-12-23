package com.edmsplus.mobile.feature.settings.applock

import com.edmsplus.mobile.core.platform.BiometricAvailability
import com.edmsplus.mobile.core.platform.BiometricResult

/** What the switch should do first. */
sealed interface LockStep {
    /** Ask for a biometric (or the screen lock) before changing anything. */
    data object Authenticate : LockStep

    /** The phone cannot check the user, so say why instead of asking. */
    data class Explain(val reason: LockBlocked) : LockStep

    /** Nothing to check: store the new value. */
    data object Apply : LockStep
}

enum class LockBlocked { NoScreenLock, NotEnrolled }

/** How a check ended, in terms of what the screen should tell the user. */
sealed interface LockOutcome {
    data object Changed : LockOutcome

    /** The user dismissed the prompt: leave everything as it was and say nothing. */
    data object Dismissed : LockOutcome
    data object TooManyAttempts : LockOutcome
    data class Blocked(val reason: LockBlocked) : LockOutcome
    data object Failed : LockOutcome
}

object AppLockRules {
    /**
     * Turning the lock on or off needs a successful check. A phone with nothing to check against cannot turn it on,
     * and gets an explanation. Turning it off is then allowed without a check, because the lock cannot be used anyway
     * and the user must not be stuck with a lock they cannot answer.
     */
    fun firstStep(availability: BiometricAvailability, turnOn: Boolean): LockStep = when {
        availability == BiometricAvailability.Available -> LockStep.Authenticate
        turnOn -> LockStep.Explain(blockedReason(availability))
        else -> LockStep.Apply
    }

    fun outcome(result: BiometricResult): LockOutcome = when (result) {
        BiometricResult.Success -> LockOutcome.Changed
        BiometricResult.Cancelled -> LockOutcome.Dismissed
        BiometricResult.LockedOut -> LockOutcome.TooManyAttempts
        is BiometricResult.Unavailable -> LockOutcome.Blocked(blockedReason(result.reason))
        is BiometricResult.Failed -> LockOutcome.Failed
    }

    fun firstStepReason(availability: BiometricAvailability): LockBlocked = blockedReason(availability)

    /** "No hardware" is told as "no screen lock": either way the fix is to set one up in system settings. */
    private fun blockedReason(availability: BiometricAvailability): LockBlocked = when (availability) {
        BiometricAvailability.NotEnrolled -> LockBlocked.NotEnrolled
        else -> LockBlocked.NoScreenLock
    }
}
