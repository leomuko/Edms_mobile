package com.edmsplus.mobile.feature.websignin.backup

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.domain.websignin.BackupCode

internal sealed interface BackupCodesUiState {
    /** Codes stay hidden until the user confirms with the device lock. */
    data class Locked(val hasScreenLock: Boolean, val checking: Boolean = false) : BackupCodesUiState
    data object Loading : BackupCodesUiState
    data class Failed(val error: DataError) : BackupCodesUiState
    data class Showing(val codes: List<BackupCode>) : BackupCodesUiState
}

internal sealed interface BackupCodesAction {
    data object Reveal : BackupCodesAction
    data object RecheckScreenLock : BackupCodesAction
    data object Retry : BackupCodesAction
    data object Copy : BackupCodesAction
    data object Save : BackupCodesAction
}
