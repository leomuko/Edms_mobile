package com.edmsplus.mobile.feature.messages.info

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.common.map
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.messages.Conversation
import com.edmsplus.mobile.core.domain.people.Person

sealed interface InfoDialog {
    data object None : InfoDialog
    data class Rename(val name: String, val showError: Boolean = false) : InfoDialog
    data class AddMembers(val selected: Set<UserNo> = emptySet()) : InfoDialog
    data class ConfirmRemove(val person: Person) : InfoDialog
    data object ConfirmLeave : InfoDialog
}

data class ConversationInfoUiState(
    val content: LoadState<Conversation> = LoadState.Loading,
    val me: UserNo? = null,
    /** Everyone in the workspace, for adding members. */
    val people: LoadState<List<Person>> = LoadState.Loading,
    val dialog: InfoDialog = InfoDialog.None,
    /** A change is being saved; further changes wait for it. */
    val busy: Boolean = false,
) {
    val addable: LoadState<List<Person>>
        get() {
            val members = content.contentOrNull()?.members.orEmpty().map { it.userNo }.toSet()
            return people.map { all -> all.filter { it.userNo !in members && it.userNo != me } }
        }
}

sealed interface ConversationInfoAction {
    data class SetMuted(val muted: Boolean) : ConversationInfoAction
    data object OpenRename : ConversationInfoAction
    data class RenameChanged(val name: String) : ConversationInfoAction
    data object ConfirmRename : ConversationInfoAction
    data object OpenAddMembers : ConversationInfoAction
    data class AddSelectionChanged(val selected: Set<UserNo>) : ConversationInfoAction
    data object RetryPeople : ConversationInfoAction
    data object ConfirmAddMembers : ConversationInfoAction
    data class RequestRemove(val person: Person) : ConversationInfoAction
    data object ConfirmRemove : ConversationInfoAction
    data object RequestLeave : ConversationInfoAction
    data object ConfirmLeave : ConversationInfoAction
    data object DismissDialog : ConversationInfoAction
    data object Retry : ConversationInfoAction
}

enum class InfoNotice { Muted, Unmuted, Renamed, MembersAdded, MemberRemoved }

sealed interface ConversationInfoEffect {
    data class Notice(val notice: InfoNotice) : ConversationInfoEffect
    data class ShowError(val error: DataError) : ConversationInfoEffect
    data object Left : ConversationInfoEffect
}
