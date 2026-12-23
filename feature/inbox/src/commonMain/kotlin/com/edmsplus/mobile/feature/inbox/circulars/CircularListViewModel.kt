package com.edmsplus.mobile.feature.inbox.circulars

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.communications.Circular
import com.edmsplus.mobile.core.domain.communications.CircularCounts
import com.edmsplus.mobile.core.domain.communications.CircularFilter
import com.edmsplus.mobile.core.domain.communications.CircularRepository
import com.edmsplus.mobile.core.navigation.InboxFilter
import kotlin.time.Clock
import kotlin.time.Instant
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

data class CircularListUiState(
    val filter: CircularFilter = CircularFilter.ALL,
    val query: String = "",
    val circulars: LoadState<List<Circular>> = LoadState.Loading,
    val counts: CircularCounts = CircularCounts(unread = 0, needsAction = 0),
    val now: Instant,
)

sealed interface CircularListAction {
    data class SelectFilter(val filter: CircularFilter) : CircularListAction

    data class QueryChanged(val query: String) : CircularListAction

    data object Retry : CircularListAction
}

fun InboxFilter.toCircularFilter(): CircularFilter = when (this) {
    InboxFilter.Default -> CircularFilter.ALL
    InboxFilter.Unread -> CircularFilter.UNREAD
    InboxFilter.NeedsAction -> CircularFilter.NEEDS_ACTION
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class CircularListViewModel(
    initialFilter: CircularFilter,
    private val circulars: CircularRepository,
    private val clock: Clock,
) : ViewModel() {
    private val _state = MutableStateFlow(CircularListUiState(filter = initialFilter, now = clock.now()))
    val state: StateFlow<CircularListUiState> = _state.asStateFlow()

    private val filter = MutableStateFlow(initialFilter)
    private val query = MutableStateFlow("")
    private val attempt = MutableStateFlow(0)

    init {
        val debounced = query.debounce { if (it.isEmpty()) 0L else QUERY_DEBOUNCE_MS }.map { it.trim() }.distinctUntilChanged()
        viewModelScope.launch {
            combine(filter, debounced, attempt) { f, q, _ -> f to q }
                .flatMapLatest { (f, q) -> circulars.circulars(f, q) }
                .collect { loaded ->
                    _state.update { current ->
                        if (loaded is LoadState.Loading && current.circulars is LoadState.Content) {
                            current
                        } else {
                            current.copy(circulars = loaded, now = clock.now())
                        }
                    }
                }
        }
        viewModelScope.launch {
            circulars.counts().collect { loaded ->
                if (loaded is LoadState.Content) _state.update { it.copy(counts = loaded.value) }
            }
        }
    }

    fun onAction(action: CircularListAction) {
        when (action) {
            is CircularListAction.SelectFilter -> {
                _state.update { it.copy(filter = action.filter) }
                filter.value = action.filter
            }
            is CircularListAction.QueryChanged -> {
                _state.update { it.copy(query = action.query) }
                query.value = action.query
            }
            CircularListAction.Retry -> {
                _state.update { it.copy(circulars = LoadState.Loading) }
                attempt.update { it + 1 }
            }
        }
    }

    private companion object {
        const val QUERY_DEBOUNCE_MS = 300L
    }
}
