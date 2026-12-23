package com.edmsplus.mobile.feature.messages.info

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.common.updatedWith
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.messages.Conversation
import com.edmsplus.mobile.core.domain.messages.ConversationKind
import com.edmsplus.mobile.core.domain.messages.ConversationRepository
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ConversationInfoViewModel(
    private val conversationId: ConversationId,
    private val conversations: ConversationRepository,
    private val directory: DirectoryRepository,
    session: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(
        ConversationInfoUiState(me = (session.session.value as? Session.Active)?.user?.userNo),
    )
    val state: StateFlow<ConversationInfoUiState> = _state.asStateFlow()

    private val _effects = Channel<ConversationInfoEffect>(Channel.BUFFERED)
    val effects: Flow<ConversationInfoEffect> = _effects.receiveAsFlow()

    private val reloads = MutableStateFlow(0)
    private var loadingPeople: Job? = null

    init {
        viewModelScope.launch {
            reloads.flatMapLatest { conversations.conversation(conversationId) }.collect(::onLoaded)
        }
        loadPeople()
    }

    private fun loadPeople() {
        loadingPeople?.cancel()
        _state.update { it.copy(people = LoadState.Loading) }
        loadingPeople = viewModelScope.launch {
            directory.people().collect { result -> _state.update { it.copy(people = it.people.updatedWith(result)) } }
        }
    }

    private fun onLoaded(result: LoadState<Conversation>) {
        _state.update { current ->
            // After leaving, the conversation is gone; keep what was shown while the screen closes.
            if (current.content is LoadState.Content && result !is LoadState.Content) current
            else current.copy(content = result)
        }
    }

    private val group: Conversation?
        get() = _state.value.content.contentOrNull()?.takeIf { it.kind == ConversationKind.GROUP }

    private fun show(dialog: InfoDialog) = _state.update { it.copy(dialog = dialog) }

    fun onAction(action: ConversationInfoAction) {
        when (action) {
            is ConversationInfoAction.SetMuted -> mute(action.muted)
            ConversationInfoAction.OpenRename -> group?.let { show(InfoDialog.Rename(it.title)) }
            is ConversationInfoAction.RenameChanged -> _state.update {
                val dialog = it.dialog as? InfoDialog.Rename ?: return@update it
                it.copy(dialog = dialog.copy(name = action.name))
            }
            ConversationInfoAction.ConfirmRename -> rename()
            ConversationInfoAction.OpenAddMembers -> group?.let { show(InfoDialog.AddMembers()) }
            is ConversationInfoAction.AddSelectionChanged -> _state.update {
                if (it.dialog !is InfoDialog.AddMembers) it else it.copy(dialog = InfoDialog.AddMembers(action.selected))
            }
            ConversationInfoAction.RetryPeople -> loadPeople()
            ConversationInfoAction.ConfirmAddMembers -> addMembers()
            is ConversationInfoAction.RequestRemove ->
                if (group != null && action.person.userNo != _state.value.me) show(InfoDialog.ConfirmRemove(action.person))
            ConversationInfoAction.ConfirmRemove -> remove()
            ConversationInfoAction.RequestLeave -> group?.let { show(InfoDialog.ConfirmLeave) }
            ConversationInfoAction.ConfirmLeave -> leave()
            ConversationInfoAction.DismissDialog -> show(InfoDialog.None)
            ConversationInfoAction.Retry -> {
                _state.update { it.copy(content = LoadState.Loading) }
                reloads.update { it + 1 }
            }
        }
    }

    private fun mute(muted: Boolean) = change(
        ConversationInfoEffect.Notice(if (muted) InfoNotice.Muted else InfoNotice.Unmuted),
    ) { conversations.setMuted(conversationId, muted) }

    private fun rename() {
        val dialog = _state.value.dialog as? InfoDialog.Rename ?: return
        val name = dialog.name.trim()
        if (name.isEmpty()) {
            show(dialog.copy(showError = true))
            return
        }
        if (name == group?.title) {
            show(InfoDialog.None)
            return
        }
        change(ConversationInfoEffect.Notice(InfoNotice.Renamed)) { conversations.rename(conversationId, name) }
    }

    private fun addMembers() {
        val dialog = _state.value.dialog as? InfoDialog.AddMembers ?: return
        if (dialog.selected.isEmpty()) return
        change(ConversationInfoEffect.Notice(InfoNotice.MembersAdded)) {
            conversations.addMembers(conversationId, dialog.selected.toList())
        }
    }

    private fun remove() {
        val dialog = _state.value.dialog as? InfoDialog.ConfirmRemove ?: return
        change(ConversationInfoEffect.Notice(InfoNotice.MemberRemoved)) {
            conversations.removeMember(conversationId, dialog.person.userNo)
        }
    }

    private fun leave() {
        if (_state.value.dialog != InfoDialog.ConfirmLeave) return
        change(ConversationInfoEffect.Left) { conversations.leave(conversationId) }
    }

    /** Runs one change at a time, closing any dialog, and reports how it went. */
    private fun change(done: ConversationInfoEffect, block: suspend () -> DataResult<Unit>) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, dialog = InfoDialog.None) }
        viewModelScope.launch {
            val result = block()
            _state.update { it.copy(busy = false) }
            _effects.send(
                when (result) {
                    is DataResult.Success -> done
                    is DataResult.Failure -> ConversationInfoEffect.ShowError(result.error)
                },
            )
        }
    }
}
