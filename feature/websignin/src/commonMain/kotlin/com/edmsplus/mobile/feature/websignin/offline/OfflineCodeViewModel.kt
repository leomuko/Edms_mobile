package com.edmsplus.mobile.feature.websignin.offline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.websignin.OfflineCode
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import com.edmsplus.mobile.core.domain.websignin.WebSignInStatus
import com.edmsplus.mobile.core.platform.ClipboardService
import com.edmsplus.mobile.feature.websignin.common.Feedback
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Shows the current one-time code. The countdown is the code's own expiry against the clock, so it is right
 * after the app was in the background, and a code past its end is hidden until the next one arrives.
 *
 * The code never waits for the set-up status, which may be unreadable without a connection.
 */
internal class OfflineCodeViewModel(
    repository: WebSignInRepository,
    private val clipboard: ClipboardService,
    private val clock: Clock,
) : ViewModel() {
    private val code = MutableStateFlow<OfflineCode?>(null)
    private val now = MutableStateFlow(clock.now())
    private val status = MutableStateFlow<LoadState<WebSignInStatus>>(LoadState.Loading)

    private val _effects = Channel<Feedback>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val state: StateFlow<OfflineCodeUiState> = combine(code, now, status, ::derive)
        .stateIn(viewModelScope, SharingStarted.Eagerly, OfflineCodeUiState.Loading)

    init {
        viewModelScope.launch { repository.offlineCode().collect { code.value = it } }
        viewModelScope.launch { repository.status().collect { status.value = it } }
    }

    fun onAction(action: OfflineCodeAction) {
        when (action) {
            OfflineCodeAction.Tick -> now.update { clock.now() }
            OfflineCodeAction.Copy -> copy()
        }
    }

    private fun copy() {
        val showing = state.value as? OfflineCodeUiState.Showing ?: return
        clipboard.copy(showing.code, sensitive = true, label = LABEL)
        if (!clipboard.showsSystemConfirmation) _effects.trySend(Feedback.Copied)
    }

    private fun derive(code: OfflineCode?, now: Instant, status: LoadState<WebSignInStatus>): OfflineCodeUiState {
        if (status is LoadState.Content && !status.value.enabled) return OfflineCodeUiState.NotSetUp
        if (code == null) return OfflineCodeUiState.Loading
        val remaining = code.validUntil - now
        if (remaining <= Duration.ZERO) return OfflineCodeUiState.Refreshing
        val periodMs = code.periodSeconds * 1000L
        return OfflineCodeUiState.Showing(
            code = code.code,
            secondsLeft = ((remaining.inWholeMilliseconds + 999) / 1000).toInt(),
            fraction = (remaining.inWholeMilliseconds.toFloat() / periodMs).coerceIn(0f, 1f),
            unverified = status is LoadState.Failed,
        )
    }

    private companion object {
        const val LABEL = "Offline code"
    }
}
