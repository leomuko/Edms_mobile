package com.edmsplus.mobile.feature.documents.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.SearchKind
import com.edmsplus.mobile.core.domain.documents.SearchRepository
import com.edmsplus.mobile.core.domain.documents.SearchResults
import com.edmsplus.mobile.core.domain.documents.SearchScope
import com.edmsplus.mobile.core.navigation.FileDetail
import com.edmsplus.mobile.core.navigation.Folder
import com.edmsplus.mobile.core.navigation.Preview
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val scope: SearchScope = SearchScope.ALL,
    val kind: SearchKind = SearchKind.ANY,
    val recent: List<String> = emptyList(),
    /** Null until the first search has been asked for. The previous results stay while a new search loads. */
    val results: LoadState<SearchResults>? = null,
) {
    val hasQuery: Boolean get() = query.isNotBlank()
    val filtered: Boolean get() = scope != SearchScope.ALL || kind != SearchKind.ANY
}

sealed interface SearchAction {
    data class QueryChanged(val text: String) : SearchAction
    data class ScopeChanged(val scope: SearchScope) : SearchAction
    data class KindChanged(val kind: SearchKind) : SearchAction
    data object ClearFilters : SearchAction
    data object Submit : SearchAction
    data class UseRecent(val query: String) : SearchAction
    data class RemoveRecent(val query: String) : SearchAction
    data object ClearRecent : SearchAction
    data class OpenFolder(val id: FolderId) : SearchAction
    data class OpenFile(val id: FileId) : SearchAction
    /** A match inside a document: opens the preview. */
    data class OpenText(val id: FileId) : SearchAction
    data object Retry : SearchAction
}

sealed interface SearchEffect {
    data class Navigate(val key: NavKey) : SearchEffect
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(private val repository: SearchRepository) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()
    private val _effects = Channel<SearchEffect>(Channel.BUFFERED)
    val effects: Flow<SearchEffect> = _effects.receiveAsFlow()
    private val retries = MutableStateFlow(0)

    init {
        viewModelScope.launch { repository.recentSearches().collect { list -> _state.update { it.copy(recent = list) } } }
        viewModelScope.launch {
            // Typing waits 300 ms for a pause; changing a chip searches at once.
            val typed = _state.map { it.query.trim() }.distinctUntilChanged().debounce(DEBOUNCE.inWholeMilliseconds)
            combine(typed, _state.map { it.scope }.distinctUntilChanged(), _state.map { it.kind }.distinctUntilChanged(), retries) { q, scope, kind, _ -> Triple(q, scope, kind) }
                .distinctUntilChanged()
                .flatMapLatest { (q, scope, kind) -> if (q.isEmpty()) flowOf(null) else repository.search(q, scope, kind) }
                .collect { loaded ->
                    _state.update { current ->
                        val keepOld = loaded is LoadState.Loading && current.results is LoadState.Content
                        current.copy(results = if (keepOld) current.results else loaded)
                    }
                }
        }
    }

    fun onAction(action: SearchAction) {
        when (action) {
            is SearchAction.QueryChanged -> _state.update { it.copy(query = action.text) }
            is SearchAction.ScopeChanged -> _state.update { it.copy(scope = action.scope) }
            is SearchAction.KindChanged -> _state.update { it.copy(kind = action.kind) }
            SearchAction.ClearFilters -> _state.update { it.copy(scope = SearchScope.ALL, kind = SearchKind.ANY) }
            SearchAction.Submit -> remember()
            is SearchAction.UseRecent -> _state.update { it.copy(query = action.query) }
            is SearchAction.RemoveRecent -> viewModelScope.launch { repository.removeRecent(action.query) }
            SearchAction.ClearRecent -> viewModelScope.launch { repository.clearRecent() }
            is SearchAction.OpenFolder -> open(Folder(action.id.value))
            is SearchAction.OpenFile -> open(FileDetail(action.id.value))
            is SearchAction.OpenText -> open(Preview(action.id.value))
            SearchAction.Retry -> retries.update { it + 1 }
        }
    }

    /** Opening a result counts as a search worth remembering. */
    private fun open(key: NavKey) {
        remember()
        _effects.trySend(SearchEffect.Navigate(key))
    }

    private fun remember() {
        val query = _state.value.query.trim()
        if (query.isNotEmpty()) viewModelScope.launch { repository.addRecent(query) }
    }

    private companion object {
        val DEBOUNCE = 300.milliseconds
    }
}
