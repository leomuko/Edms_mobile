package com.edmsplus.mobile.feature.websignin.common

import com.edmsplus.mobile.core.platform.BiometricAuthenticator
import com.edmsplus.mobile.core.platform.BiometricAvailability
import com.edmsplus.mobile.core.platform.BiometricResult

/** Wording of the system prompt. ASSUMPTION(l10n): the platform API takes plain strings, so these move with localisation. */
internal object Prompts {
    const val APPROVE_TITLE = "Approve web sign-in"
    const val APPROVE_SUBTITLE = "Confirm it's you"
    const val SETUP_TITLE = "Set up web sign-in"
    const val TURN_OFF_TITLE = "Turn off web sign-in"
    const val BACKUP_TITLE = "Show backup codes"
}

/** What the user did at the device lock prompt, reduced to what the screens need. */
internal sealed interface Confirmation {
    data object Confirmed : Confirmation
    data object Cancelled : Confirmation
    data object LockedOut : Confirmation
    data object NoScreenLock : Confirmation
    data object Failed : Confirmation
}

/** True when a biometric or the device PIN, pattern or password can confirm the user. */
internal fun BiometricAuthenticator.hasScreenLock(): Boolean = availability() == BiometricAvailability.Available

/** Checks for a screen lock first, so a phone without one never reaches the prompt. */
internal suspend fun BiometricAuthenticator.confirm(title: String, subtitle: String? = null): Confirmation {
    if (!hasScreenLock()) return Confirmation.NoScreenLock
    return when (authenticate(title, subtitle)) {
        BiometricResult.Success -> Confirmation.Confirmed
        BiometricResult.Cancelled -> Confirmation.Cancelled
        BiometricResult.LockedOut -> Confirmation.LockedOut
        is BiometricResult.Unavailable -> Confirmation.NoScreenLock
        is BiometricResult.Failed -> Confirmation.Failed
    }
}
