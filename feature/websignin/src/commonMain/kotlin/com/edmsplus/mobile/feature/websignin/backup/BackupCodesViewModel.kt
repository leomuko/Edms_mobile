package com.edmsplus.mobile.feature.websignin.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import com.edmsplus.mobile.core.platform.BiometricAuthenticator
import com.edmsplus.mobile.feature.websignin.common.BackupCodeExporter
import com.edmsplus.mobile.feature.websignin.common.Confirmation
import com.edmsplus.mobile.feature.websignin.common.Feedback
import com.edmsplus.mobile.feature.websignin.common.Prompts
import com.edmsplus.mobile.feature.websignin.common.confirm
import com.edmsplus.mobile.feature.websignin.common.hasScreenLock
import com.edmsplus.mobile.feature.websignin.common.toFeedback
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Existing backup codes. The device lock comes first; the codes are held only in this state. */
internal class BackupCodesViewModel(
    private val repository: WebSignInRepository,
    private val biometric: BiometricAuthenticator,
    private val exporter: BackupCodeExporter,
) : ViewModel() {
    private val _state = MutableStateFlow<BackupCodesUiState>(BackupCodesUiState.Locked(biometric.hasScreenLock()))
    val state = _state.asStateFlow()

    private val _effects = Channel<Feedback>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var loadJob: Job? = null

    fun onAction(action: BackupCodesAction) {
        when (action) {
            BackupCodesAction.Reveal -> reveal()
            BackupCodesAction.RecheckScreenLock -> _state.update { if (it is BackupCodesUiState.Locked) it.copy(hasScreenLock = biometric.hasScreenLock()) else it }
            BackupCodesAction.Retry -> load()
            BackupCodesAction.Copy -> showing()?.let { codes -> exporter.copy(codes)?.let { _effects.trySend(it) } }
            BackupCodesAction.Save -> showing()?.let { codes -> viewModelScope.launch { _effects.send(exporter.save(codes)) } }
        }
    }

    private fun showing() = (_state.value as? BackupCodesUiState.Showing)?.codes

    private fun reveal() {
        val locked = _state.value as? BackupCodesUiState.Locked ?: return
        if (locked.checking) return
        _state.value = locked.copy(checking = true)
        viewModelScope.launch {
            val confirmation = biometric.confirm(Prompts.BACKUP_TITLE)
            if (confirmation == Confirmation.Confirmed) {
                load()
            } else {
                _state.value = locked.copy(hasScreenLock = biometric.hasScreenLock(), checking = false)
                _effects.send(confirmation.toFeedback())
            }
        }
    }

    private fun load() {
        loadJob?.cancel()
        _state.value = BackupCodesUiState.Loading
        loadJob = viewModelScope.launch {
            repository.backupCodes().collect { codes ->
                _state.value = when (codes) {
                    LoadState.Loading -> BackupCodesUiState.Loading
                    is LoadState.Failed -> BackupCodesUiState.Failed(codes.error)
                    is LoadState.Content -> BackupCodesUiState.Showing(codes.value)
                }
            }
        }
    }
}
