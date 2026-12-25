package com.edmsplus.mobile.feature.inbox.memos.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.communications.MemoRepository
import kotlin.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MemoDetailViewModel(
    private val memoId: MemoId,
    private val memos: MemoRepository,
    private val clock: Clock,
) : ViewModel() {
    private val _state = MutableStateFlow(MemoDetailUiState(now = clock.now()))
    val state: StateFlow<MemoDetailUiState> = _state.asStateFlow()

    private val _effects = Channel<MemoDetailEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val attempt = MutableStateFlow(0)
    private var markedRead = false

    init {
        viewModelScope.launch {
            attempt.flatMapLatest { memos.memo(memoId) }.collect { loaded ->
                _state.update { it.copy(memo = loaded, now = clock.now()) }
                if (loaded is LoadState.Content) markReadOnce(loaded.value.isUnread)
            }
        }
    }

    fun onAction(action: MemoDetailAction) {
        when (action) {
            MemoDetailAction.Acknowledge -> acknowledge()
            MemoDetailAction.OpenResponse -> _state.update { it.copy(responseSheet = it.responseSheet ?: ResponseSheetState()) }
            is MemoDetailAction.ResponseChanged ->
                _state.update { it.copy(responseSheet = ResponseSheetState(action.text, showError = false)) }
            MemoDetailAction.SubmitResponse -> respond()
            MemoDetailAction.DismissResponse -> _state.update { if (it.pending == MemoPending.Responding) it else it.copy(responseSheet = null) }
            is MemoDetailAction.CommentChanged -> _state.update { it.copy(comment = action.text) }
            MemoDetailAction.SendComment -> comment()
            MemoDetailAction.MarkUnread -> markUnread()
            MemoDetailAction.ToggleRecipients -> _state.update { it.copy(recipientsExpanded = !it.recipientsExpanded) }
            is MemoDetailAction.SelectTab -> _state.update { it.copy(tab = action.tab) }
            MemoDetailAction.Retry -> {
                _state.update { it.copy(memo = LoadState.Loading) }
                attempt.update { it + 1 }
            }
        }
    }

    // Only the memo as it was when opened is marked read, so "Mark unread" is not undone by the next update.
    private fun markReadOnce(unread: Boolean) {
        if (markedRead) return
        markedRead = true
        if (unread) viewModelScope.launch { memos.markRead(memoId) }
    }

    private fun acknowledge() {
        if (!begin(MemoPending.Acknowledging)) return
        viewModelScope.launch {
            val result = memos.acknowledge(memoId)
            finish(result, Completion.Acknowledged)
        }
    }

    private fun respond() {
        val sheet = _state.value.responseSheet ?: return
        if (sheet.text.isBlank()) {
            _state.update { it.copy(responseSheet = sheet.copy(showError = true)) }
            return
        }
        if (!begin(MemoPending.Responding)) return
        viewModelScope.launch {
            val result = memos.respond(memoId, sheet.text.trim())
            // A response the server refuses stays in the sheet, so nothing typed is lost.
            if (result is DataResult.Success) _state.update { it.copy(responseSheet = null) }
            finish(result, Completion.Responded)
        }
    }

    private fun comment() {
        val text = _state.value.comment.trim()
        if (text.isEmpty() || !begin(MemoPending.Commenting)) return
        viewModelScope.launch {
            val result = memos.comment(memoId, text)
            if (result is DataResult.Success) _state.update { it.copy(comment = "") }
            finish(result, Completion.CommentAdded)
        }
    }

    private fun markUnread() {
        if (!_state.value.canMarkUnread) return
        viewModelScope.launch {
            when (val result = memos.markUnread(memoId)) {
                is DataResult.Success -> {
                    _effects.send(MemoDetailEffect.Completed(Completion.MarkedUnread))
                    _effects.send(MemoDetailEffect.Leave)
                }
                is DataResult.Failure -> _effects.send(MemoDetailEffect.Failed(result.error))
            }
        }
    }

    /** False when something is already running: a second tap does nothing. */
    private fun begin(pending: MemoPending): Boolean {
        var started = false
        _state.update {
            if (it.pending != MemoPending.None) {
                it
            } else {
                started = true
                it.copy(pending = pending)
            }
        }
        return started
    }

    private suspend fun finish(result: DataResult<*>, completion: Completion) {
        _state.update { it.copy(pending = MemoPending.None) }
        when (result) {
            is DataResult.Success -> _effects.send(MemoDetailEffect.Completed(completion))
            is DataResult.Failure -> _effects.send(MemoDetailEffect.Failed(result.error))
        }
    }
}
