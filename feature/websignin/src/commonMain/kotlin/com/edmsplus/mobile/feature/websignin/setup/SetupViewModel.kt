package com.edmsplus.mobile.feature.websignin.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import com.edmsplus.mobile.core.platform.BiometricAuthenticator
import com.edmsplus.mobile.feature.websignin.common.BackupCodeExporter
import com.edmsplus.mobile.feature.websignin.common.Confirmation
import com.edmsplus.mobile.feature.websignin.common.Feedback
import com.edmsplus.mobile.feature.websignin.common.Prompts
import com.edmsplus.mobile.feature.websignin.common.confirm
import com.edmsplus.mobile.feature.websignin.common.hasScreenLock
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Four steps: instruction, setup code (typed or scanned), lock confirmation, backup codes.
 * The backup codes live only in this state: never in saved state, a navigation key or a log.
 */
internal class SetupViewModel(
    private val repository: WebSignInRepository,
    private val biometric: BiometricAuthenticator,
    private val exporter: BackupCodeExporter,
) : ViewModel() {
    private val _state = MutableStateFlow(SetupUiState(hasScreenLock = biometric.hasScreenLock()))
    val state = _state.asStateFlow()

    private val _effects = Channel<SetupEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun onAction(action: SetupAction) {
        when (action) {
            SetupAction.Continue -> goToCodeEntry()
            SetupAction.RecheckScreenLock -> _state.update { it.copy(hasScreenLock = biometric.hasScreenLock()) }
            is SetupAction.CodeChanged -> _state.update { if (it.busy) it else it.copy(code = action.text.take(MAX_CODE_LENGTH), error = null) }
            SetupAction.SubmitCode -> submit()
            is SetupAction.QrScanned -> {
                _state.update { if (it.busy) it else it.copy(code = action.value.trim().take(MAX_CODE_LENGTH), error = null) }
                submit()
            }
            SetupAction.QrUnavailable -> _state.update { it.copy(error = SetupError.ScannerUnavailable) }
            is SetupAction.SavedChecked -> _state.update { it.copy(savedConfirmed = action.checked) }
            SetupAction.CopyCodes -> exporter.copy(_state.value.backupCodes)?.let(::message)
            SetupAction.SaveCodes -> viewModelScope.launch { _effects.send(SetupEffect.Message(exporter.save(_state.value.backupCodes))) }
            SetupAction.Finish -> if (_state.value.savedConfirmed) close()
            SetupAction.BackPressed -> back()
            SetupAction.LeaveConfirmed -> close()
            SetupAction.LeaveDismissed -> _state.update { it.copy(confirmingLeave = false) }
        }
    }

    private fun goToCodeEntry() {
        val s = _state.value
        if (s.step != SetupStep.Instruction || !s.hasScreenLock) return
        _state.update { it.copy(step = SetupStep.EnterCode, error = null) }
    }

    private fun back() {
        val s = _state.value
        if (s.busy) return
        when (s.step) {
            SetupStep.Instruction -> close()
            SetupStep.EnterCode -> _state.update { it.copy(step = SetupStep.Instruction, error = null) }
            // Once the codes are saved, leaving is safe; before that the user is asked first.
            SetupStep.BackupCodes -> if (s.savedConfirmed) close() else _state.update { it.copy(confirmingLeave = true) }
        }
    }

    /** Order matters: the lock prompt comes before the repository call, so nothing is enrolled without it. */
    private fun submit() {
        val s = _state.value
        if (s.busy || s.step != SetupStep.EnterCode) return
        if (s.code.isBlank()) {
            _state.update { it.copy(error = SetupError.EmptyCode) }
            return
        }
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val confirmation = biometric.confirm(Prompts.SETUP_TITLE)
                if (confirmation != Confirmation.Confirmed) {
                    _state.update { it.copy(error = confirmation.toError()) }
                    return@launch
                }
                when (val result = repository.enrol(s.code)) {
                    is DataResult.Success -> _state.update {
                        it.copy(step = SetupStep.BackupCodes, backupCodes = result.value, code = "", savedConfirmed = false)
                    }
                    is DataResult.Failure -> _state.update { it.copy(error = result.error.toSetupError()) }
                }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    private fun message(feedback: Feedback) {
        _effects.trySend(SetupEffect.Message(feedback))
    }

    private fun close() {
        _effects.trySend(SetupEffect.Close)
    }

    private fun Confirmation.toError(): SetupError = when (this) {
        Confirmation.Cancelled -> SetupError.Cancelled
        Confirmation.LockedOut -> SetupError.LockedOut
        Confirmation.NoScreenLock -> SetupError.NoScreenLock
        Confirmation.Failed, Confirmation.Confirmed -> SetupError.BiometricFailed
    }

    private fun DataError.toSetupError(): SetupError =
        if (this is DataError.Validation) SetupError.InvalidCode(fields["code"]) else SetupError.Failed(this)

    private companion object {
        const val MAX_CODE_LENGTH = 32
    }
}
