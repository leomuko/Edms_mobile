package com.edmsplus.mobile.feature.auth.register

import com.edmsplus.mobile.core.domain.session.PasswordRules
import com.edmsplus.mobile.feature.auth.EmailError

internal enum class ConfirmError { Required, Mismatch }

internal data class RegisterUiState(
    val fullName: String = "",
    val email: String = "",
    val password: String = "",
    val confirm: String = "",
    val nameRequired: Boolean = false,
    val emailError: EmailError? = null,
    /** True once a submit failed on the rules, so the checklist turns red for unmet rules. */
    val passwordRulesFailed: Boolean = false,
    val confirmError: ConfirmError? = null,
    val failed: Boolean = false,
    val submitting: Boolean = false,
) {
    val rules: PasswordRules get() = PasswordRules.evaluate(password)
}

internal sealed interface RegisterAction {
    data class NameChanged(val value: String) : RegisterAction
    data class EmailChanged(val value: String) : RegisterAction
    data class PasswordChanged(val value: String) : RegisterAction
    data class ConfirmChanged(val value: String) : RegisterAction
    data object Submit : RegisterAction
    data object BackToSignIn : RegisterAction
}

internal sealed interface RegisterEffect {
    data class OpenCheckEmail(val email: String) : RegisterEffect
    data object Back : RegisterEffect
}
