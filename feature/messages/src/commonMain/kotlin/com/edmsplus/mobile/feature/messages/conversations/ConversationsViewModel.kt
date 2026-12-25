package com.edmsplus.mobile.feature.messages.conversations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.messages.ConversationRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SEARCH_DELAY_MS = 250L

class ConversationsViewModel(private val conversations: ConversationRepository) : ViewModel() {
    private val _state = MutableStateFlow(ConversationsUiState())
    val state: StateFlow<ConversationsUiState> = _state.asStateFlow()

    private val retries = MutableStateFlow(0)

    init {
        observe()
    }

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private fun observe() {
        val query = _state.map { it.query.trim() }.distinctUntilChanged()
            .debounce { if (it.isEmpty()) 0L else SEARCH_DELAY_MS }
        viewModelScope.launch {
            combine(query, retries) { q, _ -> q }
                .flatMapLatest { conversations.conversations(it) }
                .collect { result ->
                    _state.update { current ->
                        // Keep the old rows while the next ones load, so typing never flashes a skeleton.
                        if (result == LoadState.Loading && current.content is LoadState.Content) current
                        else current.copy(content = result)
                    }
                }
        }
    }

    fun onAction(action: ConversationsAction) {
        when (action) {
            is ConversationsAction.QueryChanged -> _state.update { it.copy(query = action.query) }
            ConversationsAction.Retry -> {
                _state.update { it.copy(content = LoadState.Loading) }
                retries.update { it + 1 }
            }
        }
    }
}
