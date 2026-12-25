package com.edmsplus.mobile.feature.websignin.offline

internal sealed interface OfflineCodeUiState {
    data object Loading : OfflineCodeUiState

    /** Between the end of one code and the arrival of the next. The old code is no longer shown. */
    data object Refreshing : OfflineCodeUiState

    /** The repository says web sign-in is off, so no code from this phone would be accepted. */
    data object NotSetUp : OfflineCodeUiState

    data class Showing(
        val code: String,
        val secondsLeft: Int,
        val fraction: Float,
        /** True when set-up could not be checked, for example with no connection. */
        val unverified: Boolean = false,
    ) : OfflineCodeUiState
}

internal sealed interface OfflineCodeAction {
    /** Re-reads the clock. Sent about four times a second while the screen is visible, and on resume. */
    data object Tick : OfflineCodeAction
    data object Copy : OfflineCodeAction
}
