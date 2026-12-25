package com.edmsplus.mobile.feature.workspacetools.outofoffice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.DateTimeField
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCheckbox
import com.edmsplus.mobile.core.designsystem.components.EdmsRadioRow
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTextArea
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.components.PersonPicker
import com.edmsplus.mobile.core.designsystem.components.PersonRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.SegmentedTab
import com.edmsplus.mobile.core.designsystem.components.SegmentedTabs
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.aboveKeyboard
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.tools.WorkType
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.workspacetools.DiscardDialog
import com.edmsplus.mobile.feature.workspacetools.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

private val Side: Modifier
    @Composable get() = Modifier.padding(horizontal = EdmsTheme.spacing.lg)

@Composable
fun NewDelegationScreen(
    state: NewDelegationUiState,
    onAction: (NewDelegationAction) -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    EdmsScaffold(
        topBar = {
            EdmsTopBar(
                title = stringResource(Res.string.tools_ooo_new),
                onBack = { onAction(NewDelegationAction.Back) },
            )
        },
        bottomBar = {
            BottomActionBar {
                EdmsButton(
                    text = stringResource(Res.string.tools_create_delegation),
                    onClick = { onAction(NewDelegationAction.Create) },
                    modifier = Modifier.weight(1f),
                    loading = state.saving,
                    enabled = !state.saving,
                )
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            Modifier.aboveKeyboard(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(vertical = EdmsTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
        ) {
            PeriodFields(state, onAction)
            state.errors.overlaps?.let { other ->
                ErrorLine(
                    stringResource(
                        Res.string.tools_error_overlap,
                        other.delegate.name(),
                        DateText.dateTime(other.validFrom),
                        DateText.dateTime(other.validUntil),
                    ),
                )
            }
            DelegateFields(state, onAction)
            SectionHeader(stringResource(Res.string.tools_what_covered), Side)
            WorkType.entries.forEach { type ->
                EdmsCheckbox(
                    checked = type in state.coverage,
                    onCheckedChange = { onAction(NewDelegationAction.ToggleCoverage(type)) },
                    modifier = Side.fillMaxWidth(),
                    label = stringResource(
                        when (type) {
                            WorkType.WORKFLOW -> Res.string.tools_approvals
                            WorkType.MEMO -> Res.string.tools_memos
                            WorkType.TASK -> Res.string.tools_tasks
                        },
                    ),
                )
            }
            if (state.errors.coverageEmpty) ErrorLine(stringResource(Res.string.tools_error_coverage))
            EdmsTextArea(
                value = state.note,
                onValueChange = { onAction(NewDelegationAction.NoteChanged(it)) },
                modifier = Side.fillMaxWidth(),
                label = stringResource(Res.string.tools_note),
                minLines = 2,
            )
        }
    }
    if (state.picking) PersonSheet(state, onAction)
    if (state.confirmingDiscard) {
        DiscardDialog(
            message = stringResource(Res.string.tools_discard_delegation),
            onDiscard = { onAction(NewDelegationAction.ConfirmDiscard) },
            onKeep = { onAction(NewDelegationAction.KeepEditing) },
        )
    }
}

@Composable
private fun PeriodFields(state: NewDelegationUiState, onAction: (NewDelegationAction) -> Unit) {
    DateTimeField(
        label = stringResource(Res.string.tools_from),
        value = state.from,
        onValueChange = { onAction(NewDelegationAction.FromChanged(it)) },
        modifier = Side.fillMaxWidth(),
        error = if (state.errors.fromMissing) stringResource(Res.string.tools_error_from) else null,
    )
    DateTimeField(
        label = stringResource(Res.string.tools_until),
        value = state.until,
        onValueChange = { onAction(NewDelegationAction.UntilChanged(it)) },
        modifier = Side.fillMaxWidth(),
        error = state.errors.until?.let {
            stringResource(
                when (it) {
                    UntilError.Missing -> Res.string.tools_error_until_missing
                    UntilError.NotAfterStart -> Res.string.tools_error_until_order
                    UntilError.InThePast -> Res.string.tools_error_until_past
                },
            )
        },
    )
}

@Composable
private fun DelegateFields(state: NewDelegationUiState, onAction: (NewDelegationAction) -> Unit) {
    SectionHeader(stringResource(Res.string.tools_who_covers), Side)
    SegmentedTabs(
        tabs = listOf(
            SegmentedTab(stringResource(Res.string.tools_colleague)),
            SegmentedTab(stringResource(Res.string.tools_role)),
        ),
        selectedIndex = state.kind.ordinal,
        modifier = Side,
        onSelect = { onAction(NewDelegationAction.KindChanged(DelegateKind.entries[it])) },
    )
    when (state.kind) {
        DelegateKind.Colleague -> {
            state.people.contentOrNull()?.firstOrNull { it.userNo == state.person }?.let { PersonRow(it.toUi()) }
            EdmsButton(
                text = stringResource(Res.string.tools_choose_colleague),
                onClick = { onAction(NewDelegationAction.PickPerson(true)) },
                modifier = Side,
                style = ButtonStyle.Secondary,
                leadingIcon = EdmsIcons.UserRound,
            )
        }
        DelegateKind.Role -> StateHost(
            state = state.roles,
            onRetry = { onAction(NewDelegationAction.RetryRoles) },
            modifier = Modifier.fillMaxWidth(),
            skeleton = { ListSkeleton(rows = 3) },
        ) { roles ->
            Column(Modifier.selectableGroup()) {
                roles.forEach { role ->
                    EdmsRadioRow(
                        title = role.name,
                        selected = state.role == role.roleNo,
                        onClick = { onAction(NewDelegationAction.RolePicked(role.roleNo)) },
                    )
                }
            }
        }
    }
    state.errors.delegate?.let {
        ErrorLine(
            stringResource(
                when (it) {
                    DelegateError.Missing -> Res.string.tools_error_delegate
                    DelegateError.Self -> Res.string.tools_error_self
                },
            ),
        )
    }
}

@Composable
private fun PersonSheet(state: NewDelegationUiState, onAction: (NewDelegationAction) -> Unit) {
    EdmsBottomSheet(
        onDismiss = { onAction(NewDelegationAction.PickPerson(false)) },
        title = stringResource(Res.string.tools_choose_colleague),
        scrollable = false,
    ) {
        StateHost(
            state = state.people,
            onRetry = { onAction(NewDelegationAction.RetryPeople) },
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.7f),
        ) { people ->
            PersonPicker(
                people = people.map { it.toUi() },
                selectedIds = setOfNotNull(state.person?.value?.toString()),
                onSelectionChange = { ids ->
                    onAction(NewDelegationAction.PersonPicked(ids.firstOrNull()?.toLongOrNull()?.let(::UserNo)))
                },
                modifier = Modifier.fillMaxSize(),
                multiSelect = false,
                disabledIds = setOfNotNull(state.me?.value?.toString()),
                disabledReason = stringResource(Res.string.tools_thats_you),
            )
        }
    }
}

@Composable
private fun ErrorLine(text: String) =
    Text(text, Side, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.danger.content)

@Preview
@Composable
private fun NewDelegationLightPreview() = EdmsTheme(darkTheme = false) {
    NewDelegationScreen(NewDelegationUiState(), {}, SnackbarHostState())
}

@Preview
@Composable
private fun NewDelegationDarkPreview() = EdmsTheme(darkTheme = true) {
    NewDelegationScreen(NewDelegationUiState(), {}, SnackbarHostState())
}
