package com.edmsplus.mobile.feature.demo.controls

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.datafake.DemoController
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn

class DemoControlsViewModel(private val demo: DemoController) : ViewModel() {
    val state: StateFlow<DemoControlsUiState> = combine(demo.scenario, demo.currentWebSignInNumber) { scenario, number ->
        DemoControlsUiState(scenario, number)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        DemoControlsUiState(demo.scenario.value, demo.currentWebSignInNumber.value),
    )

    private val _effects = Channel<DemoControlsEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun onAction(action: DemoControlsAction) {
        val effect = when (action) {
            is DemoControlsAction.ChooseScenario -> {
                demo.setScenario(action.scenario)
                DemoControlsEffect.ScenarioChanged(action.scenario)
            }
            DemoControlsAction.SimulateWebSignIn -> {
                if (demo.simulateWebSignIn()) DemoControlsEffect.WebSignInStarted else DemoControlsEffect.WebSignInNotSetUp
            }
            DemoControlsAction.SimulateNotification -> {
                demo.simulateNotification()
                DemoControlsEffect.NotificationAdded
            }
            DemoControlsAction.ClearSignature -> {
                demo.clearSavedSignature()
                DemoControlsEffect.SignatureCleared
            }
            DemoControlsAction.ResetData -> {
                demo.reset()
                DemoControlsEffect.DataReset
            }
        }
        _effects.trySend(effect)
    }
}
