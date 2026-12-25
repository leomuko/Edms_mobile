package com.edmsplus.mobile.feature.workspacetools.teams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.AvatarStack
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsFab
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.FileRow
import com.edmsplus.mobile.core.designsystem.components.PersonRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.TeamId
import com.edmsplus.mobile.core.domain.tools.Team
import com.edmsplus.mobile.core.domain.tools.TeamMember
import com.edmsplus.mobile.core.domain.tools.TeamRole
import com.edmsplus.mobile.core.ui.formatFileSize
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.workspacetools.previewPerson
import com.edmsplus.mobile.feature.workspacetools.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun TeamsScreen(
    state: LoadState<List<Team>>,
    onOpen: (TeamId) -> Unit,
    onNew: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    EdmsScaffold(
        topBar = { EdmsTopBar(title = stringResource(Res.string.tools_teams_title), onBack = onBack) },
        floatingActionButton = {
            EdmsFab(stringResource(Res.string.tools_team_new), EdmsIcons.Plus, onClick = onNew)
        },
    ) { padding ->
        StateHost(
            state = state,
            onRetry = onRetry,
            modifier = Modifier.padding(padding).fillMaxSize(),
            emptyWhen = { it.isEmpty() },
            empty = {
                EmptyState(
                    title = stringResource(Res.string.tools_teams_empty),
                    message = stringResource(Res.string.tools_teams_empty_message),
                    icon = EdmsIcons.Users,
                )
            },
        ) { teams ->
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
            ) {
                items(teams, key = { it.id.value }) { team -> TeamCard(team) { onOpen(team.id) } }
            }
        }
    }
}

@Composable
private fun TeamCard(team: Team, onClick: () -> Unit) {
    EdmsCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            Text(
                team.name,
                style = EdmsTheme.typography.subheading,
                color = EdmsTheme.colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (team.description.isNotBlank()) {
                Text(
                    team.description,
                    style = EdmsTheme.typography.bodySmall,
                    color = EdmsTheme.colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AvatarStack(team.members.map { it.person.toUi() })
            Text(
                pluralStringResource(Res.plurals.tools_members_count, team.members.size, team.members.size),
                style = EdmsTheme.typography.label,
                color = EdmsTheme.colors.textMuted,
            )
        }
    }
}

@Composable
fun TeamDetailScreen(
    state: LoadState<Team>,
    onOpenFile: (FileId) -> Unit,
    onOpenChat: (ConversationId) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    EdmsScaffold(
        topBar = { EdmsTopBar(title = stringResource(Res.string.tools_team_title), onBack = onBack) },
    ) { padding ->
        StateHost(
            state = state,
            onRetry = onRetry,
            modifier = Modifier.padding(padding).fillMaxSize(),
            skeleton = { DetailSkeleton() },
        ) { team -> TeamContent(team, onOpenFile, onOpenChat) }
    }
}

@Composable
private fun TeamContent(team: Team, onOpenFile: (FileId) -> Unit, onOpenChat: (ConversationId) -> Unit) {
    val formatter = RelativeDateFormatter()
    val side = Modifier.padding(horizontal = EdmsTheme.spacing.lg)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = EdmsTheme.spacing.lg)) {
        item(key = "header") {
            Column(side, verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                Text(
                    team.name,
                    style = EdmsTheme.typography.title,
                    color = EdmsTheme.colors.text,
                    modifier = Modifier.semantics { heading() },
                )
                if (team.description.isNotBlank()) {
                    Text(team.description, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)
                }
                team.conversationId?.let { id ->
                    EdmsButton(
                        text = stringResource(Res.string.tools_open_chat),
                        onClick = { onOpenChat(id) },
                        modifier = Modifier.fillMaxWidth(),
                        style = ButtonStyle.Secondary,
                        leadingIcon = EdmsIcons.MessageSquare,
                    )
                }
                SectionHeader(stringResource(Res.string.tools_members))
            }
        }
        items(team.members, key = { "member-${it.person.userNo.value}" }) { member ->
            PersonRow(
                member.person.toUi(),
                trailing = if (member.role == TeamRole.OWNER) {
                    { StatusPill(stringResource(Res.string.tools_owner)) }
                } else {
                    null
                },
            )
        }
        item(key = "files-header") {
            Column(side) {
                SectionHeader(stringResource(Res.string.tools_shared_files))
                if (team.sharedFiles.isEmpty()) {
                    Text(
                        stringResource(Res.string.tools_shared_files_empty),
                        style = EdmsTheme.typography.body,
                        color = EdmsTheme.colors.textMuted,
                    )
                }
            }
        }
        items(team.sharedFiles, key = { "file-${it.id.value}" }) { file ->
            FileRow(
                name = file.name,
                kind = file.kind.toUi(),
                meta = "${formatFileSize(file.sizeBytes)} \u00b7 ${formatter.format(file.modifiedAt)}",
                onClick = { onOpenFile(file.id) },
            )
        }
    }
}

private fun previewTeam() = Team(
    TeamId("t"), "Year-end close", "Everyone working on the close.",
    listOf(TeamMember(previewPerson, TeamRole.OWNER)), emptyList(), ConversationId("c"),
)

@Preview
@Composable
private fun TeamsLightPreview() = EdmsTheme(darkTheme = false) {
    TeamsScreen(LoadState.Content(listOf(previewTeam())), {}, {}, {}, {})
}

@Preview
@Composable
private fun TeamsDarkPreview() = EdmsTheme(darkTheme = true) {
    TeamsScreen(LoadState.Content(listOf(previewTeam())), {}, {}, {}, {})
}

@Preview
@Composable
private fun TeamDetailLightPreview() = EdmsTheme(darkTheme = false) {
    TeamDetailScreen(LoadState.Content(previewTeam()), {}, {}, {}, {})
}

@Preview
@Composable
private fun TeamDetailDarkPreview() = EdmsTheme(darkTheme = true) {
    TeamDetailScreen(LoadState.Content(previewTeam()), {}, {}, {}, {})
}
