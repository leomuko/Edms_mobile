package com.edmsplus.mobile.feature.websignin.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import com.edmsplus.mobile.core.platform.BiometricAuthenticator
import com.edmsplus.mobile.feature.websignin.common.Confirmation
import com.edmsplus.mobile.feature.websignin.common.Feedback
import com.edmsplus.mobile.feature.websignin.common.Prompts
import com.edmsplus.mobile.feature.websignin.common.combineLoad
import com.edmsplus.mobile.feature.websignin.common.confirm
import com.edmsplus.mobile.feature.websignin.common.toFeedback
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class OverviewViewModel(
    private val repository: WebSignInRepository,
    private val biometric: BiometricAuthenticator,
) : ViewModel() {
    private val _state = MutableStateFlow(OverviewUiState())
    val state = _state.asStateFlow()

    private val _effects = Channel<Feedback>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val reload = MutableStateFlow(0)

    // ASSUMPTION(api): the repository has no local record of enrolment, so only what this screen has
    // already loaded is known. Unknown counts as possibly set up; the code screen says what it could not check.
    private var lastKnownEnabled: Boolean? = null

    init {
        viewModelScope.launch { observe() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun observe() {
        reload.flatMapLatest {
            combine(repository.status(), repository.devices()) { status, devices ->
                if (status is LoadState.Content) lastKnownEnabled = status.value.enabled
                combineLoad(status, devices) { s, list ->
                    OverviewData(s.enabled, s.enrolledAt, list.firstOrNull { it.isThisPhone }, list.size)
                }
            }
        }.collect { data ->
            // Keep what is on screen while a retry reloads: only a first load shows the skeleton.
            val offline = data is LoadState.Failed && data.error == DataError.Offline
            _state.update { it.copy(data = data, offerOfflineCode = offline && lastKnownEnabled != false) }
        }
    }

    fun onAction(action: OverviewAction) {
        when (action) {
            OverviewAction.Retry -> reload.update { it + 1 }
            OverviewAction.TurnOffClicked -> _state.update { it.copy(confirmingTurnOff = true) }
            OverviewAction.TurnOffDismissed -> _state.update { it.copy(confirmingTurnOff = false) }
            OverviewAction.TurnOffConfirmed -> turnOff()
        }
    }

    private fun turnOff() {
        if (_state.value.turningOff) return
        _state.update { it.copy(confirmingTurnOff = false, turningOff = true) }
        viewModelScope.launch {
            try {
                val confirmation = biometric.confirm(Prompts.TURN_OFF_TITLE)
                if (confirmation != Confirmation.Confirmed) {
                    _effects.send(confirmation.toFeedback())
                    return@launch
                }
                when (val result = repository.turnOff()) {
                    is DataResult.Success -> _effects.send(Feedback.TurnedOff)
                    is DataResult.Failure -> _effects.send(Feedback.Failed(result.error))
                }
            } finally {
                _state.update { it.copy(turningOff = false) }
            }
        }
    }
}
