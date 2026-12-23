package com.edmsplus.mobile.feature.messages.chat

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.domain.MessageId
import com.edmsplus.mobile.core.domain.messages.Conversation
import com.edmsplus.mobile.core.domain.messages.Message

data class ChatContent(
    val conversation: Conversation,
    val messages: List<Message>,
    val items: List<ChatItem>,
) {
    fun message(id: MessageId?): Message? = id?.let { wanted -> messages.firstOrNull { it.id == wanted } }
}

sealed interface ComposerMode {
    data object New : ComposerMode
    data class Reply(val messageId: MessageId, val senderName: String, val text: String) : ComposerMode
    data class Edit(val messageId: MessageId, val original: String) : ComposerMode
}

data class ChatUiState(
    val content: LoadState<ChatContent> = LoadState.Loading,
    val draft: String = "",
    val mode: ComposerMode = ComposerMode.New,
    /** Message whose options sheet is open. */
    val actionsFor: MessageId? = null,
    /** Message waiting for the delete confirmation. */
    val deleteCandidate: MessageId? = null,
    val atBottom: Boolean = true,
    /** Messages from others that arrived while the user was reading further up. */
    val unseenCount: Int = 0,
    val saving: Boolean = false,
) {
    val canSend: Boolean get() = draft.isNotBlank() && !saving && content.contentOrNull() != null
    val actionsMessage: Message? get() = content.contentOrNull()?.message(actionsFor)?.takeIf { it.hasActions }
    val deleteMessage: Message? get() = content.contentOrNull()?.message(deleteCandidate)?.takeIf { it.canDelete }
}

sealed interface ChatAction {
    data class DraftChanged(val text: String) : ChatAction
    data object Send : ChatAction
    data class Retry(val id: MessageId) : ChatAction
    data class OpenActions(val id: MessageId) : ChatAction
    data object CloseActions : ChatAction
    data class Reply(val id: MessageId) : ChatAction
    data class Edit(val id: MessageId) : ChatAction
    data object CancelComposerMode : ChatAction
    data class RequestDelete(val id: MessageId) : ChatAction
    data object ConfirmDelete : ChatAction
    data object DismissDelete : ChatAction
    data class React(val id: MessageId, val emoji: String) : ChatAction
    data class AtBottomChanged(val atBottom: Boolean) : ChatAction
    data class OnScreenChanged(val onScreen: Boolean) : ChatAction
    data object Reload : ChatAction
}

sealed interface ChatEffect {
    data object ScrollToLatest : ChatEffect
    data object MessageDeleted : ChatEffect
    data class ShowError(val error: DataError) : ChatEffect
}
