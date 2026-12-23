package com.edmsplus.mobile.feature.messages.conversations

import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.messages.Conversation

data class ConversationsUiState(
    val query: String = "",
    val content: LoadState<List<Conversation>> = LoadState.Loading,
)

sealed interface ConversationsAction {
    data class QueryChanged(val query: String) : ConversationsAction
    data object Retry : ConversationsAction
}
