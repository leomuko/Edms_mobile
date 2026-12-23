package com.edmsplus.mobile.feature.auth.workspace

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ChipItem
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.FilterChipRow
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_decline
import com.edmsplus.mobile.feature.auth.resources.auth_decline_message
import com.edmsplus.mobile.feature.auth.resources.auth_decline_title
import com.edmsplus.mobile.feature.auth.resources.auth_sign_out
import com.edmsplus.mobile.feature.auth.resources.auth_tab_invitations
import com.edmsplus.mobile.feature.auth.resources.auth_tab_join
import com.edmsplus.mobile.feature.auth.resources.auth_tab_organizations
import com.edmsplus.mobile.feature.auth.resources.auth_tab_requests
import com.edmsplus.mobile.feature.auth.resources.auth_workspace_subtitle
import com.edmsplus.mobile.feature.auth.resources.auth_workspace_title
import com.edmsplus.mobile.feature.auth.workspace.components.CreateOrganizationSheet
import com.edmsplus.mobile.feature.auth.workspace.components.InvitationsTab
import com.edmsplus.mobile.feature.auth.workspace.components.JoinTab
import com.edmsplus.mobile.feature.auth.workspace.components.OrganizationsTab
import com.edmsplus.mobile.feature.auth.workspace.components.RequestsTab
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun SelectWorkspaceScreen(
    state: SelectWorkspaceUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (SelectWorkspaceAction) -> Unit,
) {
    EdmsScaffold(
        topBar = {
            EdmsTopBar(
                title = stringResource(Res.string.auth_workspace_title),
                subtitle = stringResource(Res.string.auth_workspace_subtitle),
                onBack = if (state.fromSettings) ({ onAction(SelectWorkspaceAction.Back) }) else null,
                actions = {
                    EdmsIconButton(
                        icon = EdmsIcons.LogOut,
                        contentDescription = stringResource(Res.string.auth_sign_out),
                        onClick = { onAction(SelectWorkspaceAction.SignOut) },
                        enabled = !state.signingOut,
                    )
                },
            )
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(state, onAction)
            val content = PaddingValues(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.md)
            when (state.tab) {
                WorkspaceTab.Organizations -> OrganizationsTab(
                    organizations = state.organizations,
                    currentWorkspaceId = state.currentWorkspaceId.takeIf { state.fromSettings },
                    selectingId = state.selectingId,
                    onSelect = { onAction(SelectWorkspaceAction.Select(it)) },
                    onCreate = { onAction(SelectWorkspaceAction.OpenCreateSheet) },
                    onRetry = { onAction(SelectWorkspaceAction.RetryOrganizations) },
                    contentPadding = content,
                )
                WorkspaceTab.Invitations -> InvitationsTab(
                    invitations = state.invitations,
                    busyId = state.busyInvitationId,
                    onAccept = { onAction(SelectWorkspaceAction.Accept(it)) },
                    onDecline = { onAction(SelectWorkspaceAction.AskDecline(it)) },
                    onRetry = { onAction(SelectWorkspaceAction.RetryInvitations) },
                    contentPadding = content,
                )
                WorkspaceTab.MyRequests -> RequestsTab(
                    requests = state.requests,
                    busyId = state.busyRequestId,
                    onCancel = { onAction(SelectWorkspaceAction.CancelRequest(it)) },
                    onRetry = { onAction(SelectWorkspaceAction.RetryRequests) },
                    contentPadding = content,
                )
                WorkspaceTab.Join -> JoinTab(
                    state = state.join,
                    onIdChange = { onAction(SelectWorkspaceAction.JoinIdChanged(it)) },
                    onMessageChange = { onAction(SelectWorkspaceAction.JoinMessageChanged(it)) },
                    onSend = { onAction(SelectWorkspaceAction.SendJoinRequest) },
                    contentPadding = content,
                )
            }
        }
    }

    state.createSheet?.let { sheet ->
        CreateOrganizationSheet(
            state = sheet,
            onNameChange = { onAction(SelectWorkspaceAction.CreateNameChanged(it)) },
            onCreate = { onAction(SelectWorkspaceAction.CreateOrganization) },
            onDismiss = { onAction(SelectWorkspaceAction.DismissCreateSheet) },
        )
    }
    state.declining?.let { invitation ->
        ConfirmDialog(
            title = stringResource(Res.string.auth_decline_title, invitation.workspaceName),
            message = stringResource(Res.string.auth_decline_message),
            confirmLabel = stringResource(Res.string.auth_decline),
            onConfirm = { onAction(SelectWorkspaceAction.ConfirmDecline) },
            onDismiss = { onAction(SelectWorkspaceAction.DismissDecline) },
            destructive = true,
        )
    }
}

/** A scrolling chip row rather than four equal segments: the labels stay readable at large font sizes. */
@Composable
private fun TabRow(state: SelectWorkspaceUiState, onAction: (SelectWorkspaceAction) -> Unit) {
    val items = listOf(
        ChipItem(WorkspaceTab.Organizations.name, stringResource(Res.string.auth_tab_organizations)),
        ChipItem(WorkspaceTab.Invitations.name, stringResource(Res.string.auth_tab_invitations), state.invitationCount?.takeIf { it > 0 }),
        ChipItem(WorkspaceTab.MyRequests.name, stringResource(Res.string.auth_tab_requests)),
        ChipItem(WorkspaceTab.Join.name, stringResource(Res.string.auth_tab_join)),
    )
    FilterChipRow(
        items = items,
        selectedId = state.tab.name,
        onSelect = { onAction(SelectWorkspaceAction.SelectTab(WorkspaceTab.valueOf(it))) },
        modifier = Modifier.padding(top = EdmsTheme.spacing.sm),
    )
}

@Preview
@Composable
private fun SelectWorkspacePreview() = EdmsTheme {
    SelectWorkspaceScreen(SelectWorkspaceUiState(fromSettings = true), SnackbarHostState(), {})
}
