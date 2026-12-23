package com.edmsplus.mobile.feature.inbox.memos.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.communications.MemoFilter
import com.edmsplus.mobile.core.domain.communications.MemoRepository
import kotlin.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the repository is asked for. Changing the filter or query starts a new page; "load more" raises [limit]. */
private data class Request(val filter: MemoFilter, val query: String, val limit: Int, val attempt: Int = 0)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class MemoListViewModel(
    initialChip: MemoChip,
    private val memos: MemoRepository,
    private val clock: Clock,
    private val pageSize: Int = PAGE_SIZE,
) : ViewModel() {
    private val _state = MutableStateFlow(MemoListUiState(chip = initialChip, now = clock.now()))
    val state: StateFlow<MemoListUiState> = _state.asStateFlow()

    private val _effects = Channel<MemoListEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val request = MutableStateFlow(initialChip.filter?.let { Request(it, "", pageSize) })
    private val typedQuery = MutableStateFlow("")
    private var draftsJob: Job? = null

    init {
        observeMemos()
        observeDrafts()
        observeCounts()
        observeQuery()
    }

    fun onAction(action: MemoListAction) {
        when (action) {
            is MemoListAction.SelectChip -> selectChip(action.chip)
            is MemoListAction.QueryChanged -> {
                _state.update { it.copy(query = action.query) }
                typedQuery.value = action.query
            }
            MemoListAction.LoadMore -> loadMore()
            is MemoListAction.ToggleRead -> toggleRead(action)
            MemoListAction.Retry -> retry()
        }
    }

    private fun selectChip(chip: MemoChip) {
        if (chip == _state.value.chip) return
        _state.update { it.copy(chip = chip, loadingMore = false) }
        chip.filter?.let { filter -> request.value = Request(filter, typedQuery.value.trim(), pageSize) }
    }

    private fun loadMore() {
        val current = _state.value
        val page = (current.memos as? LoadState.Content)?.value ?: return
        val active = request.value ?: return
        if (current.loadingMore || !page.hasMore) return
        _state.update { it.copy(loadingMore = true) }
        request.value = active.copy(limit = active.limit + pageSize)
    }

    private fun toggleRead(action: MemoListAction.ToggleRead) {
        val memo = (_state.value.memos as? LoadState.Content)?.value?.items?.firstOrNull { it.id == action.id } ?: return
        // Memos the user sent have no read state of their own.
        if (memo.sentByMe) return
        viewModelScope.launch {
            val result = if (memo.isUnread) memos.markRead(memo.id) else memos.markUnread(memo.id)
            when (result) {
                is DataResult.Success -> _effects.send(MemoListEffect.MarkedRead(read = memo.isUnread))
                is DataResult.Failure -> _effects.send(MemoListEffect.Failed(result.error))
            }
        }
    }

    // The flows stay open, so a failed load recovers by asking again with a fresh request.
    private fun retry() {
        _state.update { it.copy(memos = LoadState.Loading, drafts = LoadState.Loading) }
        request.update { it?.copy(attempt = it.attempt + 1) }
        observeDrafts()
    }

    private fun observeMemos() {
        viewModelScope.launch {
            request.filterNotNull().flatMapLatest { memos.memos(it.filter, it.query, it.limit) }.collect { loaded ->
                _state.update { current ->
                    // Keep the old rows on screen while a new query or filter loads.
                    if (loaded is LoadState.Loading && current.memos is LoadState.Content) {
                        current
                    } else {
                        current.copy(memos = loaded, loadingMore = false, now = clock.now())
                    }
                }
            }
        }
    }

    private fun observeDrafts() {
        draftsJob?.cancel()
        draftsJob = viewModelScope.launch {
            memos.drafts().collect { loaded -> _state.update { it.copy(drafts = loaded) } }
        }
    }

    private fun observeCounts() {
        viewModelScope.launch {
            memos.counts().collect { loaded ->
                if (loaded is LoadState.Content) _state.update { it.copy(counts = loaded.value) }
            }
        }
    }

    private fun observeQuery() {
        viewModelScope.launch {
            typedQuery.debounce { if (it.isEmpty()) 0L else QUERY_DEBOUNCE_MS }.map { it.trim() }.distinctUntilChanged().collect { query ->
                request.update { it?.copy(query = query, limit = pageSize) }
            }
        }
    }

    companion object {
        const val PAGE_SIZE = 30
        private const val QUERY_DEBOUNCE_MS = 300L
    }
}
