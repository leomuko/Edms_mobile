package com.edmsplus.mobile.feature.settings.applock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.domain.profile.PreferencesRepository
import com.edmsplus.mobile.core.platform.BiometricAuthenticator
import com.edmsplus.mobile.core.platform.BiometricAvailability
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AppLockViewModel(
    private val preferences: PreferencesRepository,
    private val authenticator: BiometricAuthenticator,
) : ViewModel() {
    private val _state = MutableStateFlow(AppLockUiState(enabled = preferences.appPreferences.value.biometricLock))
    val state = _state.asStateFlow()
    private val _effects = Channel<AppLockEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        refreshAvailability()
        viewModelScope.launch {
            preferences.appPreferences.collect { prefs -> _state.update { it.copy(enabled = prefs.biometricLock) } }
        }
    }

    fun onAction(action: AppLockAction) {
        when (action) {
            is AppLockAction.Toggle -> toggle(action)
            AppLockAction.Refresh -> refreshAvailability()
        }
    }

    /** The phone's lock settings can change while the app is open, so this is read again on return. */
    private fun refreshAvailability() {
        val availability = authenticator.availability()
        _state.update {
            it.copy(blocked = if (availability == BiometricAvailability.Available) null else AppLockRules.firstStepReason(availability))
        }
    }

    private fun toggle(action: AppLockAction.Toggle) {
        if (_state.value.checking || action.turnOn == _state.value.enabled) return
        when (val step = AppLockRules.firstStep(authenticator.availability(), action.turnOn)) {
            is LockStep.Explain -> _state.update { it.copy(blocked = step.reason) }
            LockStep.Apply -> store(action.turnOn)
            LockStep.Authenticate -> authenticate(action)
        }
    }

    private fun authenticate(action: AppLockAction.Toggle) {
        _state.update { it.copy(checking = true) }
        viewModelScope.launch {
            val outcome = AppLockRules.outcome(authenticator.authenticate(action.promptTitle, action.promptSubtitle))
            _state.update { it.copy(checking = false) }
            when (outcome) {
                LockOutcome.Changed -> store(action.turnOn)
                LockOutcome.Dismissed -> Unit
                LockOutcome.TooManyAttempts -> _effects.trySend(AppLockEffect.TooManyAttempts)
                is LockOutcome.Blocked -> _state.update { it.copy(blocked = outcome.reason) }
                LockOutcome.Failed -> _effects.trySend(AppLockEffect.CheckFailed)
            }
        }
    }

    private fun store(turnOn: Boolean) {
        viewModelScope.launch {
            preferences.setBiometricLock(turnOn)
            _effects.trySend(AppLockEffect.Result(turnOn))
        }
    }
}
