package com.edmsplus.mobile.feature.messages.newchat

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.people.Person

data class NewMessageUiState(
    val query: String = "",
    val people: LoadState<List<Person>> = LoadState.Loading,
    /** Set while a chat is being opened, so a second tap does nothing. */
    val opening: UserNo? = null,
)

sealed interface NewMessageAction {
    data class QueryChanged(val query: String) : NewMessageAction
    data class Pick(val userNo: UserNo) : NewMessageAction
    data object Retry : NewMessageAction
}

enum class GroupError { NameRequired, MembersRequired }

data class NewGroupUiState(
    val name: String = "",
    val query: String = "",
    val people: LoadState<List<Person>> = LoadState.Loading,
    val selected: Set<UserNo> = emptySet(),
    /** True once Create was tried; errors then follow the form as it changes. */
    val attempted: Boolean = false,
    val submitting: Boolean = false,
) {
    val nameError: GroupError? get() = GroupError.NameRequired.takeIf { attempted && name.isBlank() }
    val membersError: GroupError? get() = GroupError.MembersRequired.takeIf { attempted && selected.isEmpty() }
}

sealed interface NewGroupAction {
    data class NameChanged(val name: String) : NewGroupAction
    data class QueryChanged(val query: String) : NewGroupAction
    data class Toggle(val userNo: UserNo) : NewGroupAction
    data object Create : NewGroupAction
    data object Retry : NewGroupAction
}

sealed interface NewChatEffect {
    data class OpenChat(val id: ConversationId) : NewChatEffect
    data class ShowError(val error: DataError) : NewChatEffect
}
