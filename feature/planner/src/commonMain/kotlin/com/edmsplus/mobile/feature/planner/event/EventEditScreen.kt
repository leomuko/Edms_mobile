package com.edmsplus.mobile.feature.planner.event

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.DateTimeField
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsSwitchRow
import com.edmsplus.mobile.core.designsystem.components.EdmsTextArea
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.util.aboveKeyboard
import com.edmsplus.mobile.feature.planner.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun EventEditScreen(
    state: EventEditUiState,
    onAction: (EventEditAction) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = {
            EdmsTopBar(
                title = stringResource(
                    if (state.isEdit) Res.string.planner_event_edit_title else Res.string.planner_new_event,
                ),
                onBack = { onAction(EventEditAction.Back) },
            )
        },
        bottomBar = {
            BottomActionBar {
                EdmsButton(
                    text = stringResource(if (state.isEdit) Res.string.planner_save else Res.string.planner_create),
                    onClick = { onAction(EventEditAction.Save) },
                    modifier = Modifier.weight(1f),
                    loading = state.saving,
                    enabled = !state.saving && state.load is LoadState.Content,
                )
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        StateHost(
            state = state.load,
            onRetry = { onAction(EventEditAction.Retry) },
            modifier = Modifier.aboveKeyboard(padding).fillMaxSize(),
            skeleton = { DetailSkeleton() },
        ) { EventFields(state, onAction) }
    }
    if (state.confirmingDiscard) {
        ConfirmDialog(
            title = stringResource(Res.string.planner_discard_title),
            message = stringResource(Res.string.planner_discard_message),
            confirmLabel = stringResource(Res.string.planner_discard),
            dismissLabel = stringResource(Res.string.planner_keep_editing),
            onConfirm = { onAction(EventEditAction.ConfirmDiscard) },
            onDismiss = { onAction(EventEditAction.KeepEditing) },
            destructive = true,
        )
    }
}

@Composable
private fun EventFields(state: EventEditUiState, onAction: (EventEditAction) -> Unit) {
    val form = state.form
    val errors = state.errors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
    ) {
        EdmsTextField(
            value = form.title,
            onValueChange = { onAction(EventEditAction.TitleChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(Res.string.planner_title_label),
            error = if (errors.titleMissing) stringResource(Res.string.planner_title_required) else null,
            maxLength = 120,
        )
        EdmsTextArea(
            value = form.description,
            onValueChange = { onAction(EventEditAction.DescriptionChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(Res.string.planner_description),
            minLines = 3,
        )
        EdmsTextField(
            value = form.location,
            onValueChange = { onAction(EventEditAction.LocationChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(Res.string.planner_location),
        )
        EdmsSwitchRow(
            title = stringResource(Res.string.planner_all_day),
            checked = form.allDay,
            onCheckedChange = { onAction(EventEditAction.AllDayChanged(it)) },
        )
        DateTimeField(
            label = stringResource(Res.string.planner_start),
            value = form.startAt,
            onValueChange = { onAction(EventEditAction.StartChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            includeTime = !form.allDay,
            error = if (errors.startMissing) stringResource(Res.string.planner_start_required) else null,
        )
        DateTimeField(
            label = stringResource(Res.string.planner_end),
            value = form.endAt,
            onValueChange = { onAction(EventEditAction.EndChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            includeTime = !form.allDay,
            error = when (errors.end) {
                EndError.Required -> stringResource(Res.string.planner_end_required)
                EndError.BeforeStart -> stringResource(Res.string.planner_end_before_start)
                null -> null
            },
        )
        EdmsSwitchRow(
            title = stringResource(Res.string.planner_google_title),
            subtitle = if (state.googleConnected) null else stringResource(Res.string.planner_google_subtitle),
            checked = state.googleConnected,
            onCheckedChange = {},
            enabled = false,
        )
    }
}

private val previewState = EventEditUiState(
    load = LoadState.Content(Unit),
    form = EventForm(title = "Quarterly planning", location = "Boardroom"),
)

@Preview
@Composable
private fun EventEditLightPreview() = EdmsTheme(darkTheme = false) {
    EventEditScreen(previewState, {}, SnackbarHostState())
}

@Preview
@Composable
private fun EventEditDarkPreview() = EdmsTheme(darkTheme = true) {
    EventEditScreen(previewState, {}, SnackbarHostState())
}
