package com.edmsplus.mobile.feature.auth.signin

import com.edmsplus.mobile.feature.auth.EmailError

internal enum class SignInProblem { BadCredentials, Offline, Generic }

/** What is in flight. Only one request runs at a time; the matching button shows progress. */
internal enum class SignInBusy { None, Password, Google, Microsoft }

internal data class SignInUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val keepSignedIn: Boolean = true,
    val emailError: EmailError? = null,
    val passwordRequired: Boolean = false,
    val problem: SignInProblem? = null,
    val busy: SignInBusy = SignInBusy.None,
) {
    val isBusy: Boolean get() = busy != SignInBusy.None
}

internal sealed interface SignInAction {
    data class EmailChanged(val value: String) : SignInAction
    data class PasswordChanged(val value: String) : SignInAction
    data object TogglePasswordVisible : SignInAction
    data class KeepSignedInChanged(val value: Boolean) : SignInAction
    data object SignIn : SignInAction
    data object Google : SignInAction
    data object Microsoft : SignInAction
    data object ForgotPassword : SignInAction
    data object CreateAccount : SignInAction
}

internal sealed interface SignInEffect {
    data object OpenForgotPassword : SignInEffect
    data object OpenRegister : SignInEffect
}
