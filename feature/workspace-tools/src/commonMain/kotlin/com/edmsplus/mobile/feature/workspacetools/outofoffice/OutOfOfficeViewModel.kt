package com.edmsplus.mobile.feature.workspacetools.outofoffice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.tools.Delegation
import com.edmsplus.mobile.core.domain.tools.DelegationRepository
import com.edmsplus.mobile.core.domain.tools.Delegations
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OutOfOfficeUiState(
    val delegations: LoadState<Delegations> = LoadState.Loading,
    /** The delegation the user asked to end, waiting for confirmation. */
    val ending: Delegation? = null,
    val busy: Boolean = false,
)

sealed interface OutOfOfficeAction {
    data class AskEnd(val delegation: Delegation) : OutOfOfficeAction
    data object ConfirmEnd : OutOfOfficeAction
    data object CancelEnd : OutOfOfficeAction
    data object Retry : OutOfOfficeAction
}

sealed interface OutOfOfficeEffect {
    data object Ended : OutOfOfficeEffect
    data class Failed(val error: DataError) : OutOfOfficeEffect
}

class OutOfOfficeViewModel(private val repository: DelegationRepository) : ViewModel() {
    private val _state = MutableStateFlow(OutOfOfficeUiState())
    val state = _state.asStateFlow()
    private val _effects = Channel<OutOfOfficeEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()
    private var loading: Job? = null

    init {
        load()
    }

    private fun load() {
        loading?.cancel()
        loading = viewModelScope.launch {
            repository.delegations().collect { next -> _state.update { it.copy(delegations = next) } }
        }
    }

    fun onAction(action: OutOfOfficeAction) {
        when (action) {
            is OutOfOfficeAction.AskEnd -> if (!_state.value.busy) _state.update { it.copy(ending = action.delegation) }
            OutOfOfficeAction.CancelEnd -> _state.update { it.copy(ending = null) }
            OutOfOfficeAction.ConfirmEnd -> end()
            OutOfOfficeAction.Retry -> {
                _state.update { it.copy(delegations = LoadState.Loading) }
                load()
            }
        }
    }

    private fun end() {
        val delegation = _state.value.ending ?: return
        _state.update { it.copy(ending = null, busy = true) }
        viewModelScope.launch {
            val result = repository.endNow(delegation.id)
            _state.update { it.copy(busy = false) }
            _effects.send(
                when (result) {
                    is DataResult.Success -> OutOfOfficeEffect.Ended
                    is DataResult.Failure -> OutOfOfficeEffect.Failed(result.error)
                },
            )
        }
    }
}
