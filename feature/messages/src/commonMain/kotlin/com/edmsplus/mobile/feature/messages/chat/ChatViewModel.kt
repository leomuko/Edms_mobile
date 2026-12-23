package com.edmsplus.mobile.feature.messages.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.MessageId
import com.edmsplus.mobile.core.domain.messages.Conversation
import com.edmsplus.mobile.core.domain.messages.ConversationRepository
import com.edmsplus.mobile.core.domain.messages.Message
import com.edmsplus.mobile.feature.messages.ChatDrafts
import kotlin.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val conversationId: ConversationId,
    private val conversations: ConversationRepository,
    private val drafts: ChatDrafts,
    private val clock: Clock = Clock.System,
    private val zone: TimeZone = TimeZoneContext.System.currentTimeZone(),
) : ViewModel() {
    private val _state = MutableStateFlow(ChatUiState(draft = drafts[conversationId]))
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private val _effects = Channel<ChatEffect>(Channel.BUFFERED)
    val effects: Flow<ChatEffect> = _effects.receiveAsFlow()

    private val reloads = MutableStateFlow(0)

    /** Newest message the user has had on screen; anything after it counts as new. */
    private var seenUpTo: MessageId? = null

    /** What was being written before an edit took over the composer. */
    private var draftBeforeEdit = ""

    /** False while another screen covers the chat: nothing arriving then has been read. */
    private var onScreen = true

    private val watching: Boolean get() = onScreen && _state.value.atBottom

    init {
        viewModelScope.launch {
            reloads.flatMapLatest {
                combine(conversations.conversation(conversationId), conversations.messages(conversationId), ::Pair)
            }.collect { (conversation, messages) -> onLoaded(conversation, messages) }
        }
    }

    private fun onLoaded(conversation: LoadState<Conversation>, messages: LoadState<List<Message>>) {
        val error = (conversation as? LoadState.Failed)?.error ?: (messages as? LoadState.Failed)?.error
        if (error != null) {
            _state.update { it.copy(content = LoadState.Failed(error), actionsFor = null, deleteCandidate = null) }
            return
        }
        val info = conversation.contentOrNull() ?: return
        val list = messages.contentOrNull() ?: return
        val today = clock.now().toLocalDateTime(zone).date
        val content = ChatContent(info, list, buildChatItems(list, today, zone))
        _state.update { current ->
            current.copy(
                content = LoadState.Content(content),
                unseenCount = if (watching) 0 else unseenIn(list),
            )
        }
        if (watching) seeLatest()
    }

    private fun unseenIn(messages: List<Message>): Int {
        val seen = messages.indexOfFirst { it.id == seenUpTo }
        return if (seen < 0) 0 else messages.drop(seen + 1).count { !it.fromMe }
    }

    private fun seeLatest() {
        val content = _state.value.content.contentOrNull() ?: return
        seenUpTo = content.messages.lastOrNull()?.id
        if (content.conversation.unreadCount > 0) {
            // A failure leaves the badge as it was; the next message or visit tries again.
            viewModelScope.launch { conversations.markRead(conversationId) }
        }
    }

    fun onAction(action: ChatAction) {
        when (action) {
            is ChatAction.DraftChanged -> setDraft(action.text)
            ChatAction.Send -> send()
            is ChatAction.Retry -> retry(action.id)
            is ChatAction.OpenActions -> _state.update { it.copy(actionsFor = action.id) }
            ChatAction.CloseActions -> _state.update { it.copy(actionsFor = null) }
            is ChatAction.Reply -> startReply(action.id)
            is ChatAction.Edit -> startEdit(action.id)
            ChatAction.CancelComposerMode -> leaveComposerMode()
            is ChatAction.RequestDelete -> _state.update { it.copy(actionsFor = null, deleteCandidate = action.id) }
            ChatAction.ConfirmDelete -> delete()
            ChatAction.DismissDelete -> _state.update { it.copy(deleteCandidate = null) }
            is ChatAction.React -> react(action.id, action.emoji)
            is ChatAction.AtBottomChanged -> atBottomChanged(action.atBottom)
            is ChatAction.OnScreenChanged -> {
                onScreen = action.onScreen
                if (watching) {
                    _state.update { it.copy(unseenCount = 0) }
                    seeLatest()
                }
            }
            ChatAction.Reload -> {
                _state.update { it.copy(content = LoadState.Loading) }
                reloads.update { it + 1 }
            }
        }
    }

    private fun message(id: MessageId?): Message? = _state.value.content.contentOrNull()?.message(id)

    private fun setDraft(text: String) {
        _state.update { it.copy(draft = text) }
        if (_state.value.mode !is ComposerMode.Edit) drafts[conversationId] = text
    }

    private fun atBottomChanged(atBottom: Boolean) {
        if (atBottom == _state.value.atBottom) return
        _state.update { it.copy(atBottom = atBottom, unseenCount = if (atBottom) 0 else it.unseenCount) }
        if (atBottom && onScreen) seeLatest()
    }

    private fun startReply(id: MessageId) {
        val target = message(id)?.takeIf { it.canReply } ?: return
        if (_state.value.mode is ComposerMode.Edit) leaveComposerMode()
        _state.update {
            it.copy(actionsFor = null, mode = ComposerMode.Reply(target.id, target.sender.name, target.text))
        }
    }

    private fun startEdit(id: MessageId) {
        val target = message(id)?.takeIf { it.canEdit } ?: return
        if (_state.value.mode !is ComposerMode.Edit) draftBeforeEdit = _state.value.draft
        _state.update {
            it.copy(actionsFor = null, mode = ComposerMode.Edit(target.id, target.text), draft = target.text)
        }
    }

    private fun leaveComposerMode() {
        val editing = _state.value.mode is ComposerMode.Edit
        _state.update { it.copy(mode = ComposerMode.New, draft = if (editing) draftBeforeEdit else it.draft) }
    }

    private fun send() {
        val current = _state.value
        if (!current.canSend) return
        when (val mode = current.mode) {
            is ComposerMode.Edit -> saveEdit(mode, current.draft.trim())
            ComposerMode.New -> sendNew(current.draft, null)
            is ComposerMode.Reply -> sendNew(current.draft, mode)
        }
    }

    private fun sendNew(draft: String, reply: ComposerMode.Reply?) {
        // Cleared before the call: the message shows as sending at once, and a second tap finds nothing to send.
        setDraft("")
        // Sending takes the user to the latest message, wherever they were reading.
        _state.update { it.copy(mode = ComposerMode.New, atBottom = true, unseenCount = 0) }
        _effects.trySend(ChatEffect.ScrollToLatest)
        viewModelScope.launch {
            val result = conversations.send(conversationId, draft.trim(), reply?.messageId)
            val error = (result as? DataResult.Failure)?.error ?: return@launch
            // Other failures leave a failed bubble with Retry. These never create one, so hand the text back.
            if (error is DataError.Validation || error == DataError.NotFound || error == DataError.Unauthorized) {
                if (_state.value.draft.isEmpty()) setDraft(draft)
                _effects.send(ChatEffect.ShowError(error))
            }
        }
    }

    private fun saveEdit(mode: ComposerMode.Edit, text: String) {
        if (text == mode.original) {
            leaveComposerMode()
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val result = conversations.edit(conversationId, mode.messageId, text)
            _state.update { it.copy(saving = false) }
            when (result) {
                is DataResult.Success -> if (_state.value.mode == mode) leaveComposerMode()
                is DataResult.Failure -> _effects.send(ChatEffect.ShowError(result.error))
            }
        }
    }

    private fun retry(id: MessageId) {
        if (message(id)?.canRetry != true) return
        viewModelScope.launch { report(conversations.retry(conversationId, id)) }
    }

    private fun delete() {
        val target = _state.value.deleteMessage
        _state.update { it.copy(deleteCandidate = null) }
        if (target == null) return
        val mode = _state.value.mode
        val composingAboutIt = (mode is ComposerMode.Edit && mode.messageId == target.id) ||
            (mode is ComposerMode.Reply && mode.messageId == target.id)
        if (composingAboutIt) leaveComposerMode()
        viewModelScope.launch {
            val result = conversations.delete(conversationId, target.id)
            if (report(result)) _effects.send(ChatEffect.MessageDeleted)
        }
    }

    private fun react(id: MessageId, emoji: String) {
        _state.update { it.copy(actionsFor = null) }
        if (message(id)?.canReact != true) return
        viewModelScope.launch { report(conversations.react(conversationId, id, emoji)) }
    }

    /** True on success; otherwise tells the user why. */
    private suspend fun report(result: DataResult<*>): Boolean = when (result) {
        is DataResult.Success -> true
        is DataResult.Failure -> {
            _effects.send(ChatEffect.ShowError(result.error))
            false
        }
    }
}
