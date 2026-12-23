package com.edmsplus.mobile.feature.inbox.letters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.LetterId
import com.edmsplus.mobile.core.domain.communications.Letter
import com.edmsplus.mobile.core.domain.communications.LetterCounts
import com.edmsplus.mobile.core.domain.communications.LetterDirection
import com.edmsplus.mobile.core.domain.communications.LetterFilter
import com.edmsplus.mobile.core.domain.communications.LetterRepository
import com.edmsplus.mobile.core.navigation.InboxFilter
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LetterListUiState(
    val filter: LetterFilter = LetterFilter.IN_TRAY,
    val query: String = "",
    val letters: LoadState<List<Letter>> = LoadState.Loading,
    val counts: LetterCounts = LetterCounts(unread = 0, needsAction = 0),
    val now: Instant,
)

sealed interface LetterListAction {
    data class SelectFilter(val filter: LetterFilter) : LetterListAction

    data class QueryChanged(val query: String) : LetterListAction

    data class ToggleRead(val id: LetterId) : LetterListAction

    data object Retry : LetterListAction
}

sealed interface LetterListEffect {
    data class MarkedRead(val read: Boolean) : LetterListEffect

    data class Failed(val error: DataError) : LetterListEffect
}

/** There is no "needs action" chip for letters, so that Home shortcut opens the in-tray, where those rows are tagged. */
fun InboxFilter.toLetterFilter(): LetterFilter = when (this) {
    InboxFilter.Default, InboxFilter.NeedsAction -> LetterFilter.IN_TRAY
    InboxFilter.Unread -> LetterFilter.UNREAD
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class LetterListViewModel(
    initialFilter: LetterFilter,
    private val letters: LetterRepository,
    private val clock: Clock,
) : ViewModel() {
    private val _state = MutableStateFlow(LetterListUiState(filter = initialFilter, now = clock.now()))
    val state: StateFlow<LetterListUiState> = _state.asStateFlow()

    private val _effects = Channel<LetterListEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val filter = MutableStateFlow(initialFilter)
    private val query = MutableStateFlow("")
    private val attempt = MutableStateFlow(0)

    init {
        observeLetters()
        viewModelScope.launch {
            letters.counts().collect { loaded ->
                if (loaded is LoadState.Content) _state.update { it.copy(counts = loaded.value) }
            }
        }
    }

    fun onAction(action: LetterListAction) {
        when (action) {
            is LetterListAction.SelectFilter -> {
                _state.update { it.copy(filter = action.filter) }
                filter.value = action.filter
            }
            is LetterListAction.QueryChanged -> {
                _state.update { it.copy(query = action.query) }
                query.value = action.query
            }
            is LetterListAction.ToggleRead -> toggleRead(action.id)
            LetterListAction.Retry -> {
                _state.update { it.copy(letters = LoadState.Loading) }
                attempt.update { it + 1 }
            }
        }
    }

    private fun toggleRead(id: LetterId) {
        val letter = (_state.value.letters as? LoadState.Content)?.value?.firstOrNull { it.id == id } ?: return
        // Letters the organisation sent out have no read state.
        if (letter.direction != LetterDirection.IN_TRAY) return
        viewModelScope.launch {
            val result = if (letter.isUnread) letters.markRead(id) else letters.markUnread(id)
            when (result) {
                is DataResult.Success -> _effects.send(LetterListEffect.MarkedRead(read = letter.isUnread))
                is DataResult.Failure -> _effects.send(LetterListEffect.Failed(result.error))
            }
        }
    }

    private fun observeLetters() {
        val debounced = query.debounce { if (it.isEmpty()) 0L else QUERY_DEBOUNCE_MS }.map { it.trim() }.distinctUntilChanged()
        viewModelScope.launch {
            combine(filter, debounced, attempt) { f, q, _ -> f to q }
                .flatMapLatest { (f, q) -> letters.letters(f, q) }
                .collect { loaded ->
                    _state.update { current ->
                        if (loaded is LoadState.Loading && current.letters is LoadState.Content) {
                            current
                        } else {
                            current.copy(letters = loaded, now = clock.now())
                        }
                    }
                }
        }
    }

    private companion object {
        const val QUERY_DEBOUNCE_MS = 300L
    }
}
