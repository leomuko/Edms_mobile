package com.edmsplus.mobile.feature.inbox.memos.list

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.communications.MemoCounts
import com.edmsplus.mobile.core.domain.communications.MemoDraft
import com.edmsplus.mobile.core.domain.communications.MemoFilter
import com.edmsplus.mobile.core.domain.communications.MemoPage
import com.edmsplus.mobile.core.navigation.InboxFilter
import kotlin.time.Instant

/** The chips of the memo list. Drafts are not a [MemoFilter]: they come from their own repository call. */
enum class MemoChip(val filter: MemoFilter?) {
    Inbox(MemoFilter.INBOX),
    Unread(MemoFilter.UNREAD),
    NeedsAction(MemoFilter.NEEDS_ACTION),
    Sent(MemoFilter.SENT),
    Drafts(null),
    ;

    companion object {
        fun from(filter: InboxFilter): MemoChip = when (filter) {
            InboxFilter.Default -> Inbox
            InboxFilter.Unread -> Unread
            InboxFilter.NeedsAction -> NeedsAction
        }
    }
}

data class MemoListUiState(
    val chip: MemoChip = MemoChip.Inbox,
    val query: String = "",
    val memos: LoadState<MemoPage> = LoadState.Loading,
    val drafts: LoadState<List<MemoDraft>> = LoadState.Loading,
    val counts: MemoCounts = MemoCounts(unread = 0, needsAction = 0, drafts = 0),
    val loadingMore: Boolean = false,
    /** Fixed when the list last loaded, so "Acknowledge by" and "Overdue" are decided in one place. */
    val now: Instant,
)

sealed interface MemoListAction {
    data class SelectChip(val chip: MemoChip) : MemoListAction

    data class QueryChanged(val query: String) : MemoListAction

    data object LoadMore : MemoListAction

    data class ToggleRead(val id: MemoId) : MemoListAction

    data object Retry : MemoListAction
}

sealed interface MemoListEffect {
    /** [read] is the state the memo is in now, so the text can say "Marked as read" or "Marked as unread". */
    data class MarkedRead(val read: Boolean) : MemoListEffect

    data class Failed(val error: DataError) : MemoListEffect
}
