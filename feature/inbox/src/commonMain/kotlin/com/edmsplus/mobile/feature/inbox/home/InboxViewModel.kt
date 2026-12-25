package com.edmsplus.mobile.feature.inbox.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.communications.MemoRepository
import com.edmsplus.mobile.core.domain.home.BadgeRepository
import com.edmsplus.mobile.core.navigation.InboxRoot
import com.edmsplus.mobile.core.navigation.InboxSegment
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class InboxUiState(
    val segment: InboxSegment,
    val memosUnread: Int = 0,
    val lettersUnread: Int = 0,
    val circularsUnread: Int = 0,
    val messagesUnread: Int = 0,
    /** False until memo access is known, and when there is none. */
    val canCompose: Boolean = false,
)

sealed interface InboxAction {
    data class SelectSegment(val segment: InboxSegment) : InboxAction
}

/** The shell of the Inbox tab: which segment shows and the unread counts on the tabs and the messages icon. */
class InboxViewModel(
    root: InboxRoot,
    badges: BadgeRepository,
    memos: MemoRepository,
    private val handle: SavedStateHandle,
) : ViewModel() {
    // Survives process death, so the tab reopens on the segment the user was reading.
    private val segment: StateFlow<String> = handle.getStateFlow(SEGMENT_KEY, root.segment.name)

    val state: StateFlow<InboxUiState> = combine(segment, badges.counts(), memos.counts()) { name, counts, access ->
        InboxUiState(
            segment = InboxSegment.entries.firstOrNull { it.name == name } ?: InboxSegment.Memos,
            memosUnread = counts.unreadMemos,
            lettersUnread = counts.unreadLetters,
            circularsUnread = counts.unreadCirculars,
            messagesUnread = counts.messages,
            // Offline still allows writing: the draft is kept until it can be sent.
            canCompose = access is LoadState.Content || (access is LoadState.Failed && access.error != DataError.Forbidden),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), InboxUiState(root.segment))

    fun onAction(action: InboxAction) {
        when (action) {
            is InboxAction.SelectSegment -> handle[SEGMENT_KEY] = action.segment.name
        }
    }

    private companion object {
        const val SEGMENT_KEY = "segment"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
