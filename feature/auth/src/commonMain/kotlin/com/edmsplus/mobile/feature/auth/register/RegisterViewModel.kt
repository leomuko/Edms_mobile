package com.edmsplus.mobile.feature.auth.register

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

internal class RegisterViewModel(private val session: SessionRepository) : ViewModel() {
    private val _state = MutableStateFlow(RegisterUiState())
    val state: StateFlow<RegisterUiState> = _state.asStateFlow()

    private val _effects = Channel<RegisterEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var validated = false

    fun onAction(action: RegisterAction) {
        when (action) {
            is RegisterAction.NameChanged -> edit { it.copy(fullName = action.value) }
            is RegisterAction.EmailChanged -> edit { it.copy(email = action.value) }
            is RegisterAction.PasswordChanged -> edit { it.copy(password = action.value) }
            is RegisterAction.ConfirmChanged -> edit { it.copy(confirm = action.value) }
            RegisterAction.Submit -> submit()
            RegisterAction.BackToSignIn -> _effects.trySend(RegisterEffect.Back)
        }
    }

    private fun edit(change: (RegisterUiState) -> RegisterUiState) {
        _state.update { current ->
            val next = change(current).copy(failed = false)
            if (validated) next.withFieldErrors() else next
        }
    }

    private fun RegisterUiState.withFieldErrors() = copy(
        nameRequired = fullName.isBlank(),
        emailError = validateEmail(email),
        passwordRulesFailed = !rules.satisfied,
        confirmError = when {
            confirm.isEmpty() -> ConfirmError.Required
            confirm != password -> ConfirmError.Mismatch
            else -> null
        },
    )

    private fun RegisterUiState.hasFieldErrors() =
        nameRequired || emailError != null || passwordRulesFailed || confirmError != null

    private fun submit() {
        if (_state.value.submitting) return
        validated = true
        val checked = _state.updateAndGet { it.withFieldErrors() }
        if (checked.hasFieldErrors()) return

        _state.update { it.copy(submitting = true, failed = false) }
        viewModelScope.launch {
            val email = checked.email.trim()
            when (val result = session.register(checked.fullName.trim(), email, checked.password)) {
                is DataResult.Success -> {
                    _state.update { it.copy(submitting = false) }
                    _effects.send(RegisterEffect.OpenCheckEmail(email))
                }
                is DataResult.Failure -> _state.update { it.failedWith(result.error) }
            }
        }
    }

    private fun RegisterUiState.failedWith(error: DataError): RegisterUiState = when (error) {
        is DataError.Validation -> copy(
            submitting = false,
            nameRequired = "name" in error.fields || nameRequired,
            emailError = if ("email" in error.fields) EmailError.Invalid else emailError,
            passwordRulesFailed = "password" in error.fields || passwordRulesFailed,
        )
        else -> copy(submitting = false, failed = true)
    }
}
