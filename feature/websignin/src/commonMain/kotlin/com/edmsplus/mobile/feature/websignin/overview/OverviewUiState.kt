package com.edmsplus.mobile.feature.websignin.overview

import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.websignin.WebSignInDevice
import kotlin.time.Instant

internal data class OverviewData(
    val enabled: Boolean,
    val enrolledAt: Instant?,
    val thisPhone: WebSignInDevice?,
    val deviceCount: Int,
)

internal data class OverviewUiState(
    val data: LoadState<OverviewData> = LoadState.Loading,
    val confirmingTurnOff: Boolean = false,
    /** True while the lock prompt or the repository call for "Turn off" runs. */
    val turningOff: Boolean = false,
    /** True when the load failed for lack of a connection, where the offline code is the way to sign in. */
    val offerOfflineCode: Boolean = false,
)

internal sealed interface OverviewAction {
    data object Retry : OverviewAction
    data object TurnOffClicked : OverviewAction
    data object TurnOffConfirmed : OverviewAction
    data object TurnOffDismissed : OverviewAction
}
