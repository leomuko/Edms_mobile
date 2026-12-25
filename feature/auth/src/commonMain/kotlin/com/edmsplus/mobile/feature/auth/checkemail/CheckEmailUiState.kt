package com.edmsplus.mobile.feature.auth.checkemail

import com.edmsplus.mobile.core.navigation.CheckEmailReason

internal data class CheckEmailUiState(
    val email: String,
    val reason: CheckEmailReason,
    /** Seconds until Resend is available again; zero means it can be used now. */
    val resendSeconds: Int = RESEND_DELAY_SECONDS,
    val resending: Boolean = false,
) {
    val canResend: Boolean get() = resendSeconds == 0 && !resending

    companion object {
        const val RESEND_DELAY_SECONDS = 30
    }
}

internal sealed interface CheckEmailAction {
    data object Resend : CheckEmailAction
    data object BackToSignIn : CheckEmailAction
}

internal sealed interface CheckEmailEffect {
    data object Resent : CheckEmailEffect
    data object ResendFailed : CheckEmailEffect
    data object BackToSignIn : CheckEmailEffect
}
