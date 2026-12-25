package com.edmsplus.mobile.feature.auth.forgot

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

internal class ForgotPasswordViewModel(private val session: SessionRepository) : ViewModel() {
    private val _state = MutableStateFlow(ForgotPasswordUiState())
    val state: StateFlow<ForgotPasswordUiState> = _state.asStateFlow()

    private val _effects = Channel<ForgotPasswordEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var validated = false

    fun onAction(action: ForgotPasswordAction) {
        when (action) {
            is ForgotPasswordAction.EmailChanged -> _state.update {
                it.copy(
                    email = action.value,
                    failed = false,
                    emailError = if (validated) validateEmail(action.value) else null,
                )
            }
            ForgotPasswordAction.Submit -> submit()
            ForgotPasswordAction.Back -> _effects.trySend(ForgotPasswordEffect.Back)
        }
    }

    private fun submit() {
        if (_state.value.submitting) return
        validated = true
        val checked = _state.updateAndGet { it.copy(emailError = validateEmail(it.email)) }
        if (checked.emailError != null) return

        _state.update { it.copy(submitting = true, failed = false) }
        viewModelScope.launch {
            val email = checked.email.trim()
            when (val result = session.requestPasswordReset(email)) {
                is DataResult.Success -> {
                    _state.update { it.copy(submitting = false) }
                    _effects.send(ForgotPasswordEffect.OpenCheckEmail(email))
                }
                is DataResult.Failure -> _state.update {
                    if (result.error is DataError.Validation) {
                        it.copy(submitting = false, emailError = EmailError.Invalid)
                    } else {
                        it.copy(submitting = false, failed = true)
                    }
                }
            }
        }
    }
}
