package com.edmsplus.mobile.feature.auth.workspace

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.InvitationId
import com.edmsplus.mobile.core.domain.JoinRequestId
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.session.Invitation
import com.edmsplus.mobile.core.domain.session.JoinRequest
import com.edmsplus.mobile.core.domain.session.Workspace

internal enum class WorkspaceTab { Organizations, Invitations, MyRequests, Join }

internal enum class NameError { Required, TooShort, TooLong }

internal enum class JoinError { IdRequired, NotFound, AlreadyMember, AlreadyRequested, Generic }

internal data class CreateOrganizationState(
    val name: String = "",
    val error: NameError? = null,
    val submitting: Boolean = false,
)

internal data class JoinState(
    val organizationId: String = "",
    val message: String = "",
    val error: JoinError? = null,
    val submitting: Boolean = false,
)

internal data class SelectWorkspaceUiState(
    /** True when opened from More: shows a back button and marks [currentWorkspaceId]. */
    val fromSettings: Boolean,
    val currentWorkspaceId: WorkspaceId? = null,
    val tab: WorkspaceTab = WorkspaceTab.Organizations,
    val organizations: LoadState<List<Workspace>> = LoadState.Loading,
    val invitations: LoadState<List<Invitation>> = LoadState.Loading,
    val requests: LoadState<List<JoinRequest>> = LoadState.Loading,
    val selectingId: WorkspaceId? = null,
    val busyInvitationId: InvitationId? = null,
    val busyRequestId: JoinRequestId? = null,
    /** The invitation the user is being asked to confirm declining. */
    val declining: Invitation? = null,
    val createSheet: CreateOrganizationState? = null,
    val join: JoinState = JoinState(),
    val signingOut: Boolean = false,
) {
    val invitationCount: Int? get() = (invitations as? LoadState.Content)?.value?.size
}

internal sealed interface SelectWorkspaceAction {
    data class SelectTab(val tab: WorkspaceTab) : SelectWorkspaceAction
    data class Select(val workspace: Workspace) : SelectWorkspaceAction
    data object RetryOrganizations : SelectWorkspaceAction
    data object RetryInvitations : SelectWorkspaceAction
    data object RetryRequests : SelectWorkspaceAction
    data object OpenCreateSheet : SelectWorkspaceAction
    data object DismissCreateSheet : SelectWorkspaceAction
    data class CreateNameChanged(val value: String) : SelectWorkspaceAction
    data object CreateOrganization : SelectWorkspaceAction
    data class Accept(val invitation: Invitation) : SelectWorkspaceAction
    data class AskDecline(val invitation: Invitation) : SelectWorkspaceAction
    data object DismissDecline : SelectWorkspaceAction
    data object ConfirmDecline : SelectWorkspaceAction
    data class CancelRequest(val request: JoinRequest) : SelectWorkspaceAction
    data class JoinIdChanged(val value: String) : SelectWorkspaceAction
    data class JoinMessageChanged(val value: String) : SelectWorkspaceAction
    data object SendJoinRequest : SelectWorkspaceAction
    data object SignOut : SelectWorkspaceAction
    data object Back : SelectWorkspaceAction
}

/** Plain-past-tense confirmations and failures, turned into text by the route. */
internal sealed interface WorkspaceMessage {
    data class Joined(val name: String) : WorkspaceMessage
    data class Declined(val name: String) : WorkspaceMessage
    data class Created(val name: String) : WorkspaceMessage
    data object RequestSent : WorkspaceMessage
    data object RequestCancelled : WorkspaceMessage
    data class Failed(val error: DataError) : WorkspaceMessage
}

internal sealed interface SelectWorkspaceEffect {
    data class Show(val message: WorkspaceMessage) : SelectWorkspaceEffect

    /** Leave the screen: after switching workspace, or on back. */
    data object Close : SelectWorkspaceEffect
}
