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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.CardListSkeleton
import com.edmsplus.mobile.core.designsystem.components.DataErrorState
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.ProgressBar
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.session.WorkspaceRole
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_create_organization
import com.edmsplus.mobile.feature.auth.resources.auth_create_organization_hint
import com.edmsplus.mobile.feature.auth.resources.auth_current
import com.edmsplus.mobile.feature.auth.resources.auth_member_count
import com.edmsplus.mobile.feature.auth.resources.auth_opening
import com.edmsplus.mobile.feature.auth.resources.auth_organization_id
import com.edmsplus.mobile.feature.auth.resources.auth_orgs_empty_message
import com.edmsplus.mobile.feature.auth.resources.auth_orgs_empty_title
import com.edmsplus.mobile.feature.auth.resources.auth_role_admin
import com.edmsplus.mobile.feature.auth.resources.auth_role_member
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun OrganizationsTab(
    organizations: LoadState<List<Workspace>>,
    currentWorkspaceId: WorkspaceId?,
    selectingId: WorkspaceId?,
    onSelect: (Workspace) -> Unit,
    onCreate: () -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item(key = "create") { CreateOrganizationCard(onCreate, enabled = selectingId == null) }
        when (organizations) {
            LoadState.Loading -> item(key = "loading") { CardListSkeleton(cards = 3) }
            is LoadState.Failed -> item(key = "failed") { DataErrorState(organizations.error, onRetry) }
            is LoadState.Content -> if (organizations.value.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        title = stringResource(Res.string.auth_orgs_empty_title),
                        message = stringResource(Res.string.auth_orgs_empty_message),
                        icon = EdmsIcons.Building,
                    )
                }
            } else {
                items(organizations.value, key = { it.id.value }) { workspace ->
                    OrganizationCard(
                        workspace = workspace,
                        isCurrent = workspace.id == currentWorkspaceId,
                        selecting = workspace.id == selectingId,
                        enabled = selectingId == null,
                        onClick = { onSelect(workspace) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateOrganizationCard(onClick: () -> Unit, enabled: Boolean) {
    EdmsCard(onClick = if (enabled) onClick else null, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
            IconTile(EdmsIcons.Plus, tone = Tone.Info)
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.auth_create_organization), style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text)
                Text(stringResource(Res.string.auth_create_organization_hint), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
            }
        }
    }
}

@Composable
private fun OrganizationCard(
    workspace: Workspace,
    isCurrent: Boolean,
    selecting: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val currentLabel = stringResource(Res.string.auth_current)
    EdmsCard(
        onClick = if (enabled) onClick else null,
        modifier = Modifier.fillMaxWidth().semantics { if (isCurrent) stateDescription = currentLabel },
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
            IconTile(EdmsIcons.Building, tone = if (isCurrent) Tone.Success else Tone.Neutral)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
                Text(workspace.name, style = EdmsTheme.typography.subheading, color = EdmsTheme.colors.text)
                Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        text = stringResource(if (workspace.role == WorkspaceRole.ADMIN) Res.string.auth_role_admin else Res.string.auth_role_member),
                        tone = if (workspace.role == WorkspaceRole.ADMIN) Tone.Info else Tone.Neutral,
                    )
                    if (isCurrent) StatusPill(currentLabel, tone = Tone.Success, icon = EdmsIcons.Check)
                }
                Text(
                    pluralStringResource(Res.plurals.auth_member_count, workspace.memberCount, workspace.memberCount),
                    style = EdmsTheme.typography.bodySmall,
                    color = EdmsTheme.colors.textMuted,
                )
                Text(
                    stringResource(Res.string.auth_organization_id, workspace.id.value.toString()),
                    style = EdmsTheme.typography.bodySmall,
                    color = EdmsTheme.colors.textMuted,
                )
            }
        }
        if (selecting) {
            Column(Modifier.padding(top = EdmsTheme.spacing.md), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
                ProgressBar(progress = null)
                Text(stringResource(Res.string.auth_opening), style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
            }
        }
    }
}
