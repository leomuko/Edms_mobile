package com.edmsplus.mobile.feature.inbox.circulars

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.CircularId
import com.edmsplus.mobile.core.domain.communications.Circular
import com.edmsplus.mobile.core.domain.communications.CircularRepository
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

data class CircularDetailUiState(
    val circular: LoadState<Circular> = LoadState.Loading,
    val now: Instant,
    val acknowledging: Boolean = false,
) {
    val canAcknowledge: Boolean get() = (circular as? LoadState.Content)?.value?.needsAction == true
}

sealed interface CircularDetailAction {
    data object Acknowledge : CircularDetailAction

    data object Retry : CircularDetailAction
}

sealed interface CircularDetailEffect {
    data object Acknowledged : CircularDetailEffect

    data class Failed(val error: DataError) : CircularDetailEffect
}

@OptIn(ExperimentalCoroutinesApi::class)
class CircularDetailViewModel(
    private val circularId: CircularId,
    private val circulars: CircularRepository,
    private val clock: Clock,
) : ViewModel() {
    private val _state = MutableStateFlow(CircularDetailUiState(now = clock.now()))
    val state: StateFlow<CircularDetailUiState> = _state.asStateFlow()

    private val _effects = Channel<CircularDetailEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val attempt = MutableStateFlow(0)
    private var markedRead = false

    init {
        viewModelScope.launch {
            attempt.flatMapLatest { circulars.circular(circularId) }.collect { loaded ->
                _state.update { it.copy(circular = loaded, now = clock.now()) }
                if (loaded is LoadState.Content && !markedRead) {
                    // Only the item as it was when opened is marked read, so "Mark unread" sticks.
                    markedRead = true
                    if (loaded.value.isUnread) circulars.markRead(circularId)
                }
            }
        }
    }

    fun onAction(action: CircularDetailAction) {
        when (action) {
            CircularDetailAction.Acknowledge -> acknowledge()
            CircularDetailAction.Retry -> {
                _state.update { it.copy(circular = LoadState.Loading) }
                attempt.update { it + 1 }
            }
        }
    }

    // ASSUMPTION(api): the collection has no acknowledge endpoint for circulars; the repository call stands in for it.
    private fun acknowledge() {
        val current = _state.value
        if (current.acknowledging || !current.canAcknowledge) return
        _state.update { it.copy(acknowledging = true) }
        viewModelScope.launch {
            val result = circulars.acknowledge(circularId)
            _state.update { it.copy(acknowledging = false) }
            _effects.send(
                when (result) {
                    is DataResult.Success -> CircularDetailEffect.Acknowledged
                    is DataResult.Failure -> CircularDetailEffect.Failed(result.error)
                },
            )
        }
    }
}
