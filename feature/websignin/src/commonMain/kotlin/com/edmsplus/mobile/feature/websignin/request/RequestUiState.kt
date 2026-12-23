package com.edmsplus.mobile.feature.websignin.request

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.domain.websignin.WebSignInRequest
import com.edmsplus.mobile.feature.websignin.common.Feedback

/** How a request ended. Shown instead of the form, which is then gone: there is no other way to approve. */
internal enum class RequestEnd { Approved, Denied, Reported, Cancelled, Expired }

internal enum class RequestPhase { Idle, Approving, Denying }

/** A line under the number field. The phone never says which digits are right. */
internal sealed interface RequestNotice {
    data class WrongNumber(val attemptsLeft: Int) : RequestNotice
    data object BiometricCancelled : RequestNotice
    data object LockedOut : RequestNotice
    data object NoScreenLock : RequestNotice
    data object BiometricFailed : RequestNotice
    data class Failed(val error: DataError) : RequestNotice
}

internal sealed interface RequestUiState {
    data object Loading : RequestUiState
    data class Failed(val error: DataError) : RequestUiState

    data class Active(
        val request: WebSignInRequest,
        val digits: String,
        /** Whole seconds left, worked out from the request's expiry time. */
        val secondsLeft: Int,
        /** 1 at the start of the request, 0 at expiry. */
        val fraction: Float,
        val phase: RequestPhase,
        val notice: RequestNotice?,
        val hasScreenLock: Boolean,
        val choosingDeny: Boolean,
    ) : RequestUiState {
        val canApprove: Boolean get() = digits.length == NUMBER_LENGTH && phase == RequestPhase.Idle && hasScreenLock
    }

    data class Ended(val request: WebSignInRequest, val end: RequestEnd) : RequestUiState
}

internal const val NUMBER_LENGTH = 2

internal sealed interface RequestAction {
    /** The screen is on and visible: re-reads the clock. Sent about four times a second and on resume. */
    data object Tick : RequestAction
    data class DigitsChanged(val text: String) : RequestAction
    data object Approve : RequestAction
    data object NotMeClicked : RequestAction
    data object NotMeDismissed : RequestAction
    data object JustDeny : RequestAction
    data object DenyAndReport : RequestAction
    data object RecheckScreenLock : RequestAction
}

internal sealed interface RequestEffect {
    data class Message(val feedback: Feedback) : RequestEffect
}
