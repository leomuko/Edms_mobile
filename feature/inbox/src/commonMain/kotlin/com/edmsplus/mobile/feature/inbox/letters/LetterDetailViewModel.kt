package com.edmsplus.mobile.feature.inbox.letters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.LetterId
import com.edmsplus.mobile.core.domain.communications.Letter
import com.edmsplus.mobile.core.domain.communications.LetterDirection
import com.edmsplus.mobile.core.domain.communications.LetterRepository
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LetterDetailUiState(
    val letter: LoadState<Letter> = LoadState.Loading,
    val now: Instant,
    val acknowledging: Boolean = false,
) {
    private val loaded: Letter? get() = (letter as? LoadState.Content)?.value

    /** Pinned at the bottom while the sender asks for it and the user has not done it. */
    val canAcknowledge: Boolean get() = loaded?.needsAction == true

    /** Out-tray letters were sent by the organisation, so they have no read state. */
    val canMarkUnread: Boolean get() = loaded?.direction == LetterDirection.IN_TRAY
}

sealed interface LetterDetailAction {
    data object Acknowledge : LetterDetailAction

    data object MarkUnread : LetterDetailAction

    data object Retry : LetterDetailAction
}

sealed interface LetterDetailEffect {
    data object Acknowledged : LetterDetailEffect

    data object MarkedUnread : LetterDetailEffect

    data class Failed(val error: DataError) : LetterDetailEffect
}

@OptIn(ExperimentalCoroutinesApi::class)
class LetterDetailViewModel(
    private val letterId: LetterId,
    private val letters: LetterRepository,
    private val clock: Clock,
) : ViewModel() {
    private val _state = MutableStateFlow(LetterDetailUiState(now = clock.now()))
    val state: StateFlow<LetterDetailUiState> = _state.asStateFlow()

    private val _effects = Channel<LetterDetailEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val attempt = MutableStateFlow(0)
    private var markedRead = false

    init {
        viewModelScope.launch {
            attempt.flatMapLatest { letters.letter(letterId) }.collect { loaded ->
                _state.update { it.copy(letter = loaded, now = clock.now()) }
                if (loaded is LoadState.Content && !markedRead) {
                    // Only the item as it was when opened is marked read, so "Mark unread" sticks.
                    markedRead = true
                    if (loaded.value.isUnread) letters.markRead(letterId)
                }
            }
        }
    }

    fun onAction(action: LetterDetailAction) {
        when (action) {
            LetterDetailAction.Acknowledge -> acknowledge()
            LetterDetailAction.MarkUnread -> markUnread()
            LetterDetailAction.Retry -> {
                _state.update { it.copy(letter = LoadState.Loading) }
                attempt.update { it + 1 }
            }
        }
    }

    private fun acknowledge() {
        val current = _state.value
        if (current.acknowledging || !current.canAcknowledge) return
        _state.update { it.copy(acknowledging = true) }
        viewModelScope.launch {
            val result = letters.acknowledge(letterId)
            _state.update { it.copy(acknowledging = false) }
            _effects.send(
                when (result) {
                    is DataResult.Success -> LetterDetailEffect.Acknowledged
                    is DataResult.Failure -> LetterDetailEffect.Failed(result.error)
                },
            )
        }
    }

    private fun markUnread() {
        if (!_state.value.canMarkUnread) return
        viewModelScope.launch {
            _effects.send(
                when (val result = letters.markUnread(letterId)) {
                    is DataResult.Success -> LetterDetailEffect.MarkedUnread
                    is DataResult.Failure -> LetterDetailEffect.Failed(result.error)
                },
            )
        }
    }
}
