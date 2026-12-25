package com.edmsplus.mobile.feature.inbox.memos.detail

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import kotlin.time.Instant

/** What the user still owes the sender. Pinned at the bottom of the screen until it is done. */
enum class RequiredAction { Acknowledge, Reply }

enum class MemoDetailTab { Memo, Recipients }

/** What is running now. Only one thing runs at a time, which is also the double-tap guard. */
enum class MemoPending { None, Acknowledging, Responding, Commenting }

data class ResponseSheetState(val text: String = "", val showError: Boolean = false)

data class MemoDetailUiState(
    val memo: LoadState<Memo> = LoadState.Loading,
    val now: Instant,
    val tab: MemoDetailTab = MemoDetailTab.Memo,
    val recipientsExpanded: Boolean = false,
    val pending: MemoPending = MemoPending.None,
    val responseSheet: ResponseSheetState? = null,
    val comment: String = "",
) {
    private val loaded: Memo? get() = (memo as? LoadState.Content)?.value

    val requiredAction: RequiredAction?
        get() = loaded?.takeIf { it.needsAction }?.let {
            when (it.requiredResponse) {
                RequiredResponse.ACKNOWLEDGE -> RequiredAction.Acknowledge
                RequiredResponse.FEEDBACK -> RequiredAction.Reply
                RequiredResponse.READ -> null
            }
        }

    /** Only memos the user sent show who has read them. */
    val hasRecipientsTab: Boolean get() = loaded?.sentByMe == true

    /** Marking a sent memo unread makes no sense: there is nothing unread about it. */
    val canMarkUnread: Boolean get() = loaded?.sentByMe == false

    val canSendComment: Boolean get() = comment.isNotBlank() && pending == MemoPending.None
}

sealed interface MemoDetailAction {
    data object Acknowledge : MemoDetailAction

    data object OpenResponse : MemoDetailAction

    data class ResponseChanged(val text: String) : MemoDetailAction

    data object SubmitResponse : MemoDetailAction

    data object DismissResponse : MemoDetailAction

    data class CommentChanged(val text: String) : MemoDetailAction

    data object SendComment : MemoDetailAction

    data object MarkUnread : MemoDetailAction

    data object ToggleRecipients : MemoDetailAction

    data class SelectTab(val tab: MemoDetailTab) : MemoDetailAction

    data object Retry : MemoDetailAction
}

enum class Completion { Acknowledged, Responded, CommentAdded, MarkedUnread }

sealed interface MemoDetailEffect {
    data class Completed(val what: Completion) : MemoDetailEffect

    data class Failed(val error: DataError) : MemoDetailEffect

    /** The memo is unread again, so staying would mark it read straight away. */
    data object Leave : MemoDetailEffect
}
