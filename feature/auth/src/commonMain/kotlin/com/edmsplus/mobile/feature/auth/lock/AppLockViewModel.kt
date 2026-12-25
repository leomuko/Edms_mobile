package com.edmsplus.mobile.feature.auth.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.navigation.AppLockController
import com.edmsplus.mobile.core.platform.BiometricAuthenticator
import com.edmsplus.mobile.core.platform.BiometricResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The shell decides when to lock. This asks for the biometric check as soon as the screen appears, and
 * again on Unlock. The title comes from the route because the platform prompt needs plain strings.
 */
internal class AppLockViewModel(
    private val promptTitle: String,
    private val authenticator: BiometricAuthenticator,
    private val lock: AppLockController,
    private val session: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(AppLockUiState())
    val state: StateFlow<AppLockUiState> = _state.asStateFlow()

    init {
        unlock()
    }

    fun onAction(action: AppLockAction) {
        when (action) {
            AppLockAction.Unlock -> unlock()
            AppLockAction.SignInWithPassword -> signOut()
        }
    }

    private fun unlock() {
        if (_state.value.authenticating || _state.value.signingOut) return
        _state.update { it.copy(authenticating = true, problem = null) }
        viewModelScope.launch {
            val result = authenticator.authenticate(promptTitle)
            _state.update { it.copy(authenticating = false, problem = result.toProblem()) }
            if (result is BiometricResult.Success) lock.unlock()
        }
    }

    private fun BiometricResult.toProblem(): LockProblem? = when (this) {
        BiometricResult.Success, BiometricResult.Cancelled -> null
        BiometricResult.LockedOut -> LockProblem.LockedOut
        is BiometricResult.Unavailable -> LockProblem.Unavailable
        is BiometricResult.Failed -> LockProblem.Failed
    }

    private fun signOut() {
        if (_state.value.signingOut) return
        _state.update { it.copy(signingOut = true) }
        viewModelScope.launch {
            session.signOut()
            _state.update { it.copy(signingOut = false) }
        }
    }
}
