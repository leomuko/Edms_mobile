package com.edmsplus.mobile.feature.tasks.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.DateTimeField
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsChip
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsSwitchRow
import com.edmsplus.mobile.core.designsystem.components.EdmsTextArea
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.PersonPicker
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.aboveKeyboard
import com.edmsplus.mobile.core.domain.tasks.TaskPriority
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.tasks.label
import com.edmsplus.mobile.feature.tasks.previewTaskEditState
import com.edmsplus.mobile.feature.tasks.resources.Res
import com.edmsplus.mobile.feature.tasks.resources.tasks_all_day_switch
import com.edmsplus.mobile.feature.tasks.resources.tasks_assign
import com.edmsplus.mobile.feature.tasks.resources.tasks_assignees
import com.edmsplus.mobile.feature.tasks.resources.tasks_assignees_helper
import com.edmsplus.mobile.feature.tasks.resources.tasks_create
import com.edmsplus.mobile.feature.tasks.resources.tasks_description
import com.edmsplus.mobile.feature.tasks.resources.tasks_discard
import com.edmsplus.mobile.feature.tasks.resources.tasks_discard_message
import com.edmsplus.mobile.feature.tasks.resources.tasks_discard_title
import com.edmsplus.mobile.feature.tasks.resources.tasks_due
import com.edmsplus.mobile.feature.tasks.resources.tasks_due_before_start
import com.edmsplus.mobile.feature.tasks.resources.tasks_edit_title
import com.edmsplus.mobile.feature.tasks.resources.tasks_keep_editing
import com.edmsplus.mobile.feature.tasks.resources.tasks_new_title
import com.edmsplus.mobile.feature.tasks.resources.tasks_pick_done
import com.edmsplus.mobile.feature.tasks.resources.tasks_priority
import com.edmsplus.mobile.feature.tasks.resources.tasks_save
import com.edmsplus.mobile.feature.tasks.resources.tasks_start
import com.edmsplus.mobile.feature.tasks.resources.tasks_title_label
import com.edmsplus.mobile.feature.tasks.resources.tasks_title_required
import com.edmsplus.mobile.feature.tasks.resources.tasks_title_too_long
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun TaskEditScreen(
    state: TaskEditUiState,
    onAction: (TaskEditAction) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = {
            EdmsTopBar(
                title = stringResource(if (state.isEdit) Res.string.tasks_edit_title else Res.string.tasks_new_title),
                onBack = { onAction(TaskEditAction.Back) },
            )
        },
        bottomBar = {
            BottomActionBar {
                EdmsButton(
                    text = stringResource(if (state.isEdit) Res.string.tasks_save else Res.string.tasks_create),
                    onClick = { onAction(TaskEditAction.Save) },
                    modifier = Modifier.weight(1f),
                    loading = state.saving,
                    enabled = !state.saving,
                )
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        StateHost(
            state = state.load,
            onRetry = { onAction(TaskEditAction.Retry) },
            modifier = Modifier.aboveKeyboard(padding).fillMaxSize(),
            skeleton = { DetailSkeleton() },
        ) { TaskForm(state, onAction) }
    }
    if (state.pickingAssignees) AssigneeSheet(state, onAction)
    if (state.confirmingDiscard) {
        ConfirmDialog(
            title = stringResource(Res.string.tasks_discard_title),
            message = stringResource(Res.string.tasks_discard_message),
            confirmLabel = stringResource(Res.string.tasks_discard),
            dismissLabel = stringResource(Res.string.tasks_keep_editing),
            onConfirm = { onAction(TaskEditAction.ConfirmDiscard) },
            onDismiss = { onAction(TaskEditAction.KeepEditing) },
            destructive = true,
        )
    }
}

@Composable
private fun TaskForm(state: TaskEditUiState, onAction: (TaskEditAction) -> Unit) {
    val form = state.form
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
    ) {
        EdmsTextField(
            value = form.title,
            onValueChange = { onAction(TaskEditAction.TitleChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(Res.string.tasks_title_label),
            error = when {
                // Shown at once: a title saved elsewhere can already be over the limit.
                form.title.trim().length > TaskFormRules.MAX_TITLE ->
                    stringResource(Res.string.tasks_title_too_long, TaskFormRules.MAX_TITLE)
                state.errors.title == TitleError.Required -> stringResource(Res.string.tasks_title_required)
                else -> null
            },
            // The field refuses any edit that stays over its cap, so lift the cap until the title fits.
            maxLength = TaskFormRules.MAX_TITLE.takeIf { form.title.length <= it },
        )
        EdmsTextArea(
            value = form.description,
            onValueChange = { onAction(TaskEditAction.DescriptionChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(Res.string.tasks_description),
            minLines = 3,
        )
        AssigneeField(state, onAction)
        EdmsSwitchRow(
            title = stringResource(Res.string.tasks_all_day_switch),
            checked = form.allDay,
            onCheckedChange = { onAction(TaskEditAction.AllDayChanged(it)) },
        )
        DateTimeField(
            label = stringResource(Res.string.tasks_start),
            value = form.startAt,
            onValueChange = { onAction(TaskEditAction.StartChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            includeTime = !form.allDay,
            clearable = true,
        )
        DateTimeField(
            label = stringResource(Res.string.tasks_due),
            value = form.dueAt,
            onValueChange = { onAction(TaskEditAction.DueChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            includeTime = !form.allDay,
            clearable = true,
            error = state.errors.due?.let { stringResource(Res.string.tasks_due_before_start) },
        )
        SectionHeader(stringResource(Res.string.tasks_priority))
        FlowRow(
            Modifier.selectableGroup().fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
        ) {
            TaskPriority.entries.forEach { priority ->
                EdmsChip(
                    label = "${priority.name} ${priority.label()}",
                    selected = form.priority == priority,
                    onClick = { onAction(TaskEditAction.PriorityChanged(priority)) },
                )
            }
        }
    }
}

@Composable
private fun AssigneeField(state: TaskEditUiState, onAction: (TaskEditAction) -> Unit) {
    SectionHeader(stringResource(Res.string.tasks_assignees))
    EdmsCard(onClick = { onAction(TaskEditAction.PickAssignees(true)) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
                if (state.assigneePeople.isEmpty()) {
                    Text(stringResource(Res.string.tasks_assign), style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted)
                }
                state.assigneePeople.forEach { person ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                        Avatar(person.toUi(), size = 28.dp)
                        Text(person.name, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)
                    }
                }
            }
            Icon(EdmsIcons.ChevronRight, contentDescription = null, tint = EdmsTheme.colors.textMuted)
        }
    }
    Text(stringResource(Res.string.tasks_assignees_helper), style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
}

@Composable
private fun AssigneeSheet(state: TaskEditUiState, onAction: (TaskEditAction) -> Unit) {
    EdmsBottomSheet(
        onDismiss = { onAction(TaskEditAction.PickAssignees(false)) },
        title = stringResource(Res.string.tasks_assignees),
        scrollable = false,
    ) {
        StateHost(
            state = state.people,
            onRetry = { onAction(TaskEditAction.RetryPeople) },
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.7f),
        ) { people ->
            PersonPicker(
                people = people.map { it.toUi() },
                selectedIds = state.form.assignees.map { it.value.toString() }.toSet(),
                onSelectionChange = { ids -> onAction(TaskEditAction.AssigneesChanged(ids.mapNotNull { it.toLongOrNull() }.toSet())) },
                modifier = Modifier.fillMaxSize(),
            )
        }
        EdmsButton(
            text = stringResource(Res.string.tasks_pick_done),
            onClick = { onAction(TaskEditAction.PickAssignees(false)) },
            modifier = Modifier.fillMaxWidth().padding(EdmsTheme.spacing.lg),
            style = ButtonStyle.Primary,
        )
    }
}

@Preview
@Composable
private fun TaskEditLightPreview() = EdmsTheme(darkTheme = false) {
    TaskEditScreen(previewTaskEditState, {}, remember { SnackbarHostState() })
}

@Preview
@Composable
private fun TaskEditDarkPreview() = EdmsTheme(darkTheme = true) {
    TaskEditScreen(previewTaskEditState, {}, remember { SnackbarHostState() })
}
