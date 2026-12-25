package com.edmsplus.mobile.feature.websignin.devices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import com.edmsplus.mobile.core.platform.BiometricAuthenticator
import com.edmsplus.mobile.feature.websignin.common.Confirmation
import com.edmsplus.mobile.feature.websignin.common.Feedback
import com.edmsplus.mobile.feature.websignin.common.Prompts
import com.edmsplus.mobile.feature.websignin.common.confirm
import com.edmsplus.mobile.feature.websignin.common.toFeedback
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class DevicesViewModel(
    private val repository: WebSignInRepository,
    private val biometric: BiometricAuthenticator,
) : ViewModel() {
    private val _state = MutableStateFlow(DevicesUiState())
    val state = _state.asStateFlow()

    private val _effects = Channel<DevicesEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val reload = MutableStateFlow(0)

    init {
        viewModelScope.launch { observe() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun observe() {
        reload.flatMapLatest { repository.devices() }.collect { devices -> _state.update { it.copy(devices = devices) } }
    }

    fun onAction(action: DevicesAction) {
        when (action) {
            DevicesAction.Retry -> reload.update { it + 1 }
            is DevicesAction.RemoveClicked -> _state.update { it.copy(confirmingRemove = action.device) }
            DevicesAction.RemoveDismissed -> _state.update { it.copy(confirmingRemove = null) }
            DevicesAction.RemoveConfirmed -> remove()
        }
    }

    private fun remove() {
        val device = _state.value.confirmingRemove ?: return
        if (_state.value.removing) return
        _state.update { it.copy(confirmingRemove = null, removing = true) }
        viewModelScope.launch {
            try {
                // Removing this phone turns web sign-in off, so it needs the same proof as turning it off.
                if (device.isThisPhone) {
                    val confirmation = biometric.confirm(Prompts.TURN_OFF_TITLE)
                    if (confirmation != Confirmation.Confirmed) {
                        _effects.send(DevicesEffect.Message(confirmation.toFeedback()))
                        return@launch
                    }
                }
                when (val result = repository.removeDevice(device.id)) {
                    is DataResult.Success -> {
                        _effects.send(DevicesEffect.Message(Feedback.DeviceRemoved))
                        if (device.isThisPhone) _effects.send(DevicesEffect.Close)
                    }
                    is DataResult.Failure -> _effects.send(DevicesEffect.Message(Feedback.Failed(result.error)))
                }
            } finally {
                _state.update { it.copy(removing = false) }
            }
        }
    }
}
