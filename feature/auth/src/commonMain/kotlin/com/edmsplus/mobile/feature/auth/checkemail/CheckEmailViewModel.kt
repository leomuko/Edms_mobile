package com.edmsplus.mobile.feature.auth.checkemail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.navigation.CheckEmailReason
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class CheckEmailViewModel(
    private val email: String,
    private val reason: CheckEmailReason,
    private val session: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(CheckEmailUiState(email, reason))
    val state: StateFlow<CheckEmailUiState> = _state.asStateFlow()

    private val _effects = Channel<CheckEmailEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var countdown: Job? = null

    init {
        startCountdown()
    }

    fun onAction(action: CheckEmailAction) {
        when (action) {
            CheckEmailAction.Resend -> resend()
            CheckEmailAction.BackToSignIn -> _effects.trySend(CheckEmailEffect.BackToSignIn)
        }
    }

    private fun resend() {
        if (!_state.value.canResend) return
        _state.update { it.copy(resending = true) }
        viewModelScope.launch {
            val result = when (reason) {
                CheckEmailReason.Registration -> session.resendVerification(email)
                CheckEmailReason.PasswordReset -> session.requestPasswordReset(email)
            }
            _state.update { it.copy(resending = false) }
            when (result) {
                is DataResult.Success -> {
                    startCountdown()
                    _effects.send(CheckEmailEffect.Resent)
                }
                is DataResult.Failure -> _effects.send(CheckEmailEffect.ResendFailed)
            }
        }
    }

    private fun startCountdown() {
        countdown?.cancel()
        _state.update { it.copy(resendSeconds = CheckEmailUiState.RESEND_DELAY_SECONDS) }
        countdown = viewModelScope.launch {
            while (_state.value.resendSeconds > 0) {
                delay(ONE_SECOND_MILLIS)
                _state.update { it.copy(resendSeconds = it.resendSeconds - 1) }
            }
        }
    }

    private companion object {
        const val ONE_SECOND_MILLIS = 1_000L
    }
}
