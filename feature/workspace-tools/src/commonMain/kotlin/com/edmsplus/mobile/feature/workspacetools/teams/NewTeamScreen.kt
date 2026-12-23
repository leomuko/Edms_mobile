package com.edmsplus.mobile.feature.workspacetools.teams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTextArea
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.PersonPicker
import com.edmsplus.mobile.core.designsystem.components.PersonRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.aboveKeyboard
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.workspacetools.DiscardDialog
import com.edmsplus.mobile.feature.workspacetools.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun NewTeamScreen(state: NewTeamUiState, onAction: (NewTeamAction) -> Unit, snackbarHostState: SnackbarHostState) {
    EdmsScaffold(
        topBar = {
            EdmsTopBar(title = stringResource(Res.string.tools_team_new), onBack = { onAction(NewTeamAction.Back) })
        },
        bottomBar = {
            BottomActionBar {
                EdmsButton(
                    text = stringResource(Res.string.tools_create_team),
                    onClick = { onAction(NewTeamAction.Create) },
                    modifier = Modifier.weight(1f),
                    loading = state.saving,
                    enabled = !state.saving,
                )
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        val side = Modifier.padding(horizontal = EdmsTheme.spacing.lg)
        Column(
            Modifier.aboveKeyboard(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(vertical = EdmsTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
        ) {
            EdmsTextField(
                value = state.name,
                onValueChange = { onAction(NewTeamAction.NameChanged(it)) },
                modifier = side.fillMaxWidth(),
                label = stringResource(Res.string.tools_team_name),
                error = if (state.nameMissing) stringResource(Res.string.tools_team_name_required) else null,
                maxLength = 60,
            )
            EdmsTextArea(
                value = state.description,
                onValueChange = { onAction(NewTeamAction.DescriptionChanged(it)) },
                modifier = side.fillMaxWidth(),
                label = stringResource(Res.string.tools_description),
                minLines = 3,
            )
            SectionHeader(stringResource(Res.string.tools_members), side)
            Text(
                stringResource(Res.string.tools_team_you_owner),
                style = EdmsTheme.typography.bodySmall,
                color = EdmsTheme.colors.textMuted,
                modifier = side,
            )
            state.people.contentOrNull().orEmpty().filter { it.userNo in state.members }.forEach { PersonRow(it.toUi()) }
            EdmsButton(
                text = stringResource(Res.string.tools_add_members),
                onClick = { onAction(NewTeamAction.PickMembers(true)) },
                modifier = side,
                style = ButtonStyle.Secondary,
                leadingIcon = EdmsIcons.UserPlus,
            )
        }
    }
    if (state.picking) {
        EdmsBottomSheet(
            onDismiss = { onAction(NewTeamAction.PickMembers(false)) },
            title = stringResource(Res.string.tools_add_members),
            scrollable = false,
        ) {
            StateHost(
                state = state.people,
                onRetry = { onAction(NewTeamAction.RetryPeople) },
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.7f),
            ) { people ->
                PersonPicker(
                    people = people.map { it.toUi() },
                    selectedIds = state.members.map { it.value.toString() }.toSet(),
                    onSelectionChange = { ids ->
                        onAction(NewTeamAction.MembersChanged(ids.mapNotNull { it.toLongOrNull()?.let(::UserNo) }.toSet()))
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            EdmsButton(
                text = stringResource(Res.string.tools_done),
                onClick = { onAction(NewTeamAction.PickMembers(false)) },
                modifier = Modifier.fillMaxWidth().padding(EdmsTheme.spacing.lg),
            )
        }
    }
    if (state.confirmingDiscard) {
        DiscardDialog(
            message = stringResource(Res.string.tools_discard_team),
            onDiscard = { onAction(NewTeamAction.ConfirmDiscard) },
            onKeep = { onAction(NewTeamAction.KeepEditing) },
        )
    }
}

@Preview
@Composable
private fun NewTeamLightPreview() = EdmsTheme(darkTheme = false) {
    NewTeamScreen(NewTeamUiState(name = "Year-end close"), {}, SnackbarHostState())
}

@Preview
@Composable
private fun NewTeamDarkPreview() = EdmsTheme(darkTheme = true) {
    NewTeamScreen(NewTeamUiState(name = "Year-end close"), {}, SnackbarHostState())
}
