package com.edmsplus.mobile.feature.websignin.devices

import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.websignin.WebSignInDevice
import com.edmsplus.mobile.feature.websignin.common.Feedback

internal data class DevicesUiState(
    val devices: LoadState<List<WebSignInDevice>> = LoadState.Loading,
    /** The device the user is being asked to remove. */
    val confirmingRemove: WebSignInDevice? = null,
    val removing: Boolean = false,
)

internal sealed interface DevicesAction {
    data object Retry : DevicesAction
    data class RemoveClicked(val device: WebSignInDevice) : DevicesAction
    data object RemoveConfirmed : DevicesAction
    data object RemoveDismissed : DevicesAction
}

internal sealed interface DevicesEffect {
    data class Message(val feedback: Feedback) : DevicesEffect

    /** Removing this phone turns the feature off, so there is nothing left to show here. */
    data object Close : DevicesEffect
}
