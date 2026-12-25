package com.edmsplus.mobile.feature.auth.workspace.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.CardListSkeleton
import com.edmsplus.mobile.core.designsystem.components.DataErrorState
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.InvitationId
import com.edmsplus.mobile.core.domain.session.Invitation
import com.edmsplus.mobile.core.domain.session.WorkspaceRole
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_accept
import com.edmsplus.mobile.feature.auth.resources.auth_decline
import com.edmsplus.mobile.feature.auth.resources.auth_invitations_empty_message
import com.edmsplus.mobile.feature.auth.resources.auth_invitations_empty_title
import com.edmsplus.mobile.feature.auth.resources.auth_invited_by
import com.edmsplus.mobile.feature.auth.resources.auth_role_admin
import com.edmsplus.mobile.feature.auth.resources.auth_role_member
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun InvitationsTab(
    invitations: LoadState<List<Invitation>>,
    busyId: InvitationId?,
    onAccept: (Invitation) -> Unit,
    onDecline: (Invitation) -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
) {
    val dates = remember { RelativeDateFormatter() }
    when (invitations) {
        LoadState.Loading -> CardListSkeleton(Modifier.padding(contentPadding))
        is LoadState.Failed -> DataErrorState(invitations.error, onRetry)
        is LoadState.Content -> if (invitations.value.isEmpty()) {
            EmptyState(
                title = stringResource(Res.string.auth_invitations_empty_title),
                message = stringResource(Res.string.auth_invitations_empty_message),
                icon = EdmsIcons.Mail,
            )
        } else {
            LazyColumn(
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(invitations.value, key = { it.id.value }) { invitation ->
                    InvitationCard(invitation, dates.format(invitation.invitedAt), busyId == invitation.id, busyId == null, onAccept, onDecline)
                }
            }
        }
    }
}

@Composable
private fun InvitationCard(
    invitation: Invitation,
    invitedAt: String,
    busy: Boolean,
    enabled: Boolean,
    onAccept: (Invitation) -> Unit,
    onDecline: (Invitation) -> Unit,
) {
    EdmsCard(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
            IconTile(EdmsIcons.Mail, tone = Tone.Info)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
                Text(invitation.workspaceName, style = EdmsTheme.typography.subheading, color = EdmsTheme.colors.text)
                Text(
                    stringResource(Res.string.auth_invited_by, invitation.invitedBy, invitedAt),
                    style = EdmsTheme.typography.bodySmall,
                    color = EdmsTheme.colors.textMuted,
                )
                StatusPill(
                    stringResource(if (invitation.role == WorkspaceRole.ADMIN) Res.string.auth_role_admin else Res.string.auth_role_member),
                    tone = if (invitation.role == WorkspaceRole.ADMIN) Tone.Info else Tone.Neutral,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = EdmsTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EdmsButton(
                text = stringResource(Res.string.auth_decline),
                onClick = { onDecline(invitation) },
                modifier = Modifier.weight(1f),
                style = ButtonStyle.Secondary,
                enabled = enabled,
            )
            EdmsButton(
                text = stringResource(Res.string.auth_accept),
                onClick = { onAccept(invitation) },
                modifier = Modifier.weight(1f),
                enabled = enabled,
                loading = busy,
            )
        }
    }
}
