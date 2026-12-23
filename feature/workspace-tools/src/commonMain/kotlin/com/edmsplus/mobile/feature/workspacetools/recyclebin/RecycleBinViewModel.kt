package com.edmsplus.mobile.feature.workspacetools.recyclebin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.DeletedItemId
import com.edmsplus.mobile.core.domain.tools.DeletedItem
import com.edmsplus.mobile.core.domain.tools.RecycleBinRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecycleBinUiState(
    val query: String = "",
    /** The query [items] answers; lags behind [query] while results load. */
    val shownQuery: String = "",
    val items: LoadState<List<DeletedItem>> = LoadState.Loading,
    val pendingDelete: DeletedItem? = null,
    val busy: Set<DeletedItemId> = emptySet(),
)

sealed interface RecycleBinAction {
    data class QueryChanged(val value: String) : RecycleBinAction
    data class Restore(val item: DeletedItem) : RecycleBinAction
    data class AskDelete(val item: DeletedItem) : RecycleBinAction
    data object ConfirmDelete : RecycleBinAction
    data object CancelDelete : RecycleBinAction
    data object Retry : RecycleBinAction
}

sealed interface RecycleBinEffect {
    data class Restored(val name: String) : RecycleBinEffect
    data class Deleted(val name: String) : RecycleBinEffect
    data class Failed(val error: DataError) : RecycleBinEffect
}

class RecycleBinViewModel(private val bin: RecycleBinRepository) : ViewModel() {
    private val _state = MutableStateFlow(RecycleBinUiState())
    val state = _state.asStateFlow()
    private val _effects = Channel<RecycleBinEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()
    private var loading: Job? = null

    init {
        load()
    }

    /** Old results stay on screen until the new ones arrive, so typing never flashes a skeleton. */
    private fun load() {
        loading?.cancel()
        val query = _state.value.query
        loading = viewModelScope.launch {
            bin.items(query).collect { next ->
                _state.update {
                    if (next is LoadState.Loading && it.items is LoadState.Content) {
                        it
                    } else {
                        it.copy(items = next, shownQuery = query)
                    }
                }
            }
        }
    }

    fun onAction(action: RecycleBinAction) {
        when (action) {
            is RecycleBinAction.QueryChanged -> {
                _state.update { it.copy(query = action.value) }
                load()
            }
            is RecycleBinAction.Restore -> run(action.item, RecycleBinEffect.Restored(action.item.name)) {
                bin.restore(action.item.id)
            }
            is RecycleBinAction.AskDelete ->
                if (BinRules.canDeletePermanently(action.item)) _state.update { it.copy(pendingDelete = action.item) }
            RecycleBinAction.CancelDelete -> _state.update { it.copy(pendingDelete = null) }
            RecycleBinAction.ConfirmDelete -> {
                val item = _state.value.pendingDelete ?: return
                _state.update { it.copy(pendingDelete = null) }
                run(item, RecycleBinEffect.Deleted(item.name)) { bin.deletePermanently(item.id) }
            }
            RecycleBinAction.Retry -> {
                _state.update { it.copy(items = LoadState.Loading) }
                load()
            }
        }
    }

    private fun run(item: DeletedItem, success: RecycleBinEffect, call: suspend () -> DataResult<Unit>) {
        if (item.id in _state.value.busy) return
        _state.update { it.copy(busy = it.busy + item.id) }
        viewModelScope.launch {
            val result = call()
            _state.update { it.copy(busy = it.busy - item.id) }
            _effects.send(
                when (result) {
                    is DataResult.Success -> success
                    is DataResult.Failure -> RecycleBinEffect.Failed(result.error)
                },
            )
        }
    }
}
