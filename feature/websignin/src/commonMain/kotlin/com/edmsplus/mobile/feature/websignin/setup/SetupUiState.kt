package com.edmsplus.mobile.feature.websignin.setup

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.domain.websignin.BackupCode
import com.edmsplus.mobile.feature.websignin.common.Feedback

internal enum class SetupStep { Instruction, EnterCode, BackupCodes }

/** Why a step did not move on. Each maps to one line of text under the field. */
internal sealed interface SetupError {
    data object EmptyCode : SetupError

    /** [message] is the repository's own explanation of what is wrong with the code. */
    data class InvalidCode(val message: String?) : SetupError
    data object Cancelled : SetupError
    data object LockedOut : SetupError
    data object NoScreenLock : SetupError
    data object BiometricFailed : SetupError
    data object ScannerUnavailable : SetupError
    data class Failed(val error: DataError) : SetupError
}

internal data class SetupUiState(
    val step: SetupStep = SetupStep.Instruction,
    /** False when the phone has no screen lock: set-up is explained and blocked. */
    val hasScreenLock: Boolean = true,
    val code: String = "",
    val error: SetupError? = null,
    /** True while the lock prompt or the enrolment runs. */
    val busy: Boolean = false,
    val backupCodes: List<BackupCode> = emptyList(),
    val savedConfirmed: Boolean = false,
    val confirmingLeave: Boolean = false,
)

internal sealed interface SetupAction {
    data object Continue : SetupAction
    data object RecheckScreenLock : SetupAction
    data class CodeChanged(val text: String) : SetupAction
    data object SubmitCode : SetupAction
    data class QrScanned(val value: String) : SetupAction
    data object QrUnavailable : SetupAction
    data class SavedChecked(val checked: Boolean) : SetupAction
    data object CopyCodes : SetupAction
    data object SaveCodes : SetupAction
    data object Finish : SetupAction
    data object BackPressed : SetupAction
    data object LeaveConfirmed : SetupAction
    data object LeaveDismissed : SetupAction
}

internal sealed interface SetupEffect {
    data class Message(val feedback: Feedback) : SetupEffect
    data object Close : SetupEffect
}
