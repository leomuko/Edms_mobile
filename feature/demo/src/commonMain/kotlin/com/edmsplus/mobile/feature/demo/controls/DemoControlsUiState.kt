package com.edmsplus.mobile.feature.demo.controls

import com.edmsplus.mobile.core.datafake.Scenario

data class DemoControlsUiState(
    val scenario: Scenario = Scenario.Normal,
    /** The number the computer would show, while a simulated web sign-in is pending. */
    val webSignInNumber: String? = null,
)

sealed interface DemoControlsAction {
    data class ChooseScenario(val scenario: Scenario) : DemoControlsAction
    data object SimulateWebSignIn : DemoControlsAction
    data object SimulateNotification : DemoControlsAction
    data object ClearSignature : DemoControlsAction
    data object ResetData : DemoControlsAction
}

/** What the screen confirms with a snackbar. */
sealed interface DemoControlsEffect {
    data class ScenarioChanged(val scenario: Scenario) : DemoControlsEffect
    data object WebSignInStarted : DemoControlsEffect
    data object WebSignInNotSetUp : DemoControlsEffect
    data object NotificationAdded : DemoControlsEffect
    data object SignatureCleared : DemoControlsEffect
    data object DataReset : DemoControlsEffect
}
