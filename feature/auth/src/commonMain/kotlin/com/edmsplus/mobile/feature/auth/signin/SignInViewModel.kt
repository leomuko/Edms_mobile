package com.edmsplus.mobile.feature.auth.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.feature.auth.EmailError
import com.edmsplus.mobile.feature.auth.validateEmail
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

/**
 * On success nothing is navigated here: the shell swaps the signed-out graph when the session changes.
 * Fields are checked on submit, and live afterwards so a fixed field loses its error at once.
 */
internal class SignInViewModel(private val session: SessionRepository) : ViewModel() {
    private val _state = MutableStateFlow(SignInUiState())
    val state: StateFlow<SignInUiState> = _state.asStateFlow()

    private val _effects = Channel<SignInEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var validated = false

    fun onAction(action: SignInAction) {
        when (action) {
            is SignInAction.EmailChanged -> edit { it.copy(email = action.value, problem = null) }
            is SignInAction.PasswordChanged -> edit { it.copy(password = action.value, problem = null) }
            SignInAction.TogglePasswordVisible -> _state.update { it.copy(passwordVisible = !it.passwordVisible) }
            is SignInAction.KeepSignedInChanged -> _state.update { it.copy(keepSignedIn = action.value) }
            SignInAction.SignIn -> submit()
            SignInAction.Google -> federated(SignInBusy.Google) { session.signInWithGoogle(_state.value.keepSignedIn) }
            SignInAction.Microsoft -> federated(SignInBusy.Microsoft) { session.signInWithMicrosoft(_state.value.keepSignedIn) }
            SignInAction.ForgotPassword -> _effects.trySend(SignInEffect.OpenForgotPassword)
            SignInAction.CreateAccount -> _effects.trySend(SignInEffect.OpenRegister)
        }
    }

    private fun edit(change: (SignInUiState) -> SignInUiState) {
        _state.update { current ->
            val next = change(current)
            if (validated) next.withFieldErrors() else next
        }
    }

    private fun SignInUiState.withFieldErrors() = copy(
        emailError = validateEmail(email),
        passwordRequired = password.isEmpty(),
    )

    private fun submit() {
        if (_state.value.isBusy) return
        validated = true
        val checked = _state.updateAndGet { it.withFieldErrors().copy(problem = null) }
        if (checked.emailError != null || checked.passwordRequired) return

        _state.update { it.copy(busy = SignInBusy.Password) }
        viewModelScope.launch {
            handle(session.signIn(checked.email.trim(), checked.password, checked.keepSignedIn))
        }
    }

    private fun federated(busy: SignInBusy, request: suspend () -> DataResult<Unit>) {
        if (_state.value.isBusy) return
        _state.update { it.copy(busy = busy, problem = null) }
        viewModelScope.launch { handle(request()) }
    }

    private fun handle(result: DataResult<Unit>) {
        _state.update { current ->
            when (result) {
                is DataResult.Success -> current.copy(busy = SignInBusy.None)
                is DataResult.Failure -> current.failedWith(result.error)
            }
        }
    }

    private fun SignInUiState.failedWith(error: DataError): SignInUiState = when (error) {
        is DataError.Validation -> copy(
            busy = SignInBusy.None,
            emailError = if ("email" in error.fields) EmailError.Invalid else emailError,
            passwordRequired = "password" in error.fields || passwordRequired,
        )
        DataError.Unauthorized -> copy(busy = SignInBusy.None, problem = SignInProblem.BadCredentials)
        DataError.Offline -> copy(busy = SignInBusy.None, problem = SignInProblem.Offline)
        else -> copy(busy = SignInBusy.None, problem = SignInProblem.Generic)
    }
}
