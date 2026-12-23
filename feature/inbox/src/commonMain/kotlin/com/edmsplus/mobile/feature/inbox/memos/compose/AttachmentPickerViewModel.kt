package com.edmsplus.mobile.feature.inbox.memos.compose

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.SearchRepository
import com.edmsplus.mobile.core.domain.documents.SearchScope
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

data class AttachmentPickerUiState(
    val query: String = "",
    /** Recent files while the search box is empty, search hits once something is typed. */
    val files: LoadState<List<FileItem>> = LoadState.Loading,
)

/** Finds EDMS files to attach to a memo: recent files first, then search by name. */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class AttachmentPickerViewModel(
    private val documents: DocumentsRepository,
    private val search: SearchRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(AttachmentPickerUiState())
    val state: StateFlow<AttachmentPickerUiState> = _state.asStateFlow()

    private val query = MutableStateFlow("")
    private val attempt = MutableStateFlow(0)

    init {
        val debounced = query.debounce { if (it.isEmpty()) 0L else QUERY_DEBOUNCE_MS }.map { it.trim() }.distinctUntilChanged()
        viewModelScope.launch {
            combine(debounced, attempt) { text, _ -> text }
                .flatMapLatest { text ->
                    if (text.isEmpty()) {
                        documents.recentFiles(RECENT_LIMIT)
                    } else {
                        search.search(text, SearchScope.FILES).map { loaded -> loaded.mapContent { results -> results.files.map { it.file } } }
                    }
                }
                .collect { loaded ->
                    // The old list stays while the next one loads, so typing does not flash a skeleton.
                    _state.update { if (loaded is LoadState.Loading && it.files is LoadState.Content) it else it.copy(files = loaded) }
                }
        }
    }

    fun onQueryChanged(text: String) {
        _state.update { it.copy(query = text) }
        query.value = text
    }

    fun retry() {
        _state.update { it.copy(files = LoadState.Loading) }
        attempt.update { it + 1 }
    }

    private companion object {
        const val QUERY_DEBOUNCE_MS = 300L
        const val RECENT_LIMIT = 20
    }
}

private inline fun <T, R> LoadState<T>.mapContent(transform: (T) -> R): LoadState<R> = when (this) {
    LoadState.Loading -> LoadState.Loading
    is LoadState.Content -> LoadState.Content(transform(value))
    is LoadState.Failed -> this
}
