package com.edmsplus.mobile.feature.auth.forgot

import com.edmsplus.mobile.feature.auth.EmailError

internal data class ForgotPasswordUiState(
    val email: String = "",
    val emailError: EmailError? = null,
    val failed: Boolean = false,
    val submitting: Boolean = false,
)

internal sealed interface ForgotPasswordAction {
    data class EmailChanged(val value: String) : ForgotPasswordAction
    data object Submit : ForgotPasswordAction
    data object Back : ForgotPasswordAction
}

internal sealed interface ForgotPasswordEffect {
    data class OpenCheckEmail(val email: String) : ForgotPasswordEffect
    data object Back : ForgotPasswordEffect
}
