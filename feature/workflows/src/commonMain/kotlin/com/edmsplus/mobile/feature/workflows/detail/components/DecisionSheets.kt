package com.edmsplus.mobile.feature.workflows.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.DataErrorState
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsRadioRow
import com.edmsplus.mobile.core.designsystem.components.EdmsTextArea
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.components.PersonPicker
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.workflows.Workflow
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.workflows.detail.DecisionKind
import com.edmsplus.mobile.feature.workflows.detail.DecisionSheetState
import com.edmsplus.mobile.feature.workflows.detail.SheetStatus
import com.edmsplus.mobile.feature.workflows.detail.SubmitFailure
import com.edmsplus.mobile.feature.workflows.detail.WorkflowDetailAction
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_action_approve
import com.edmsplus.mobile.feature.workflows.resources.wf_action_send_back
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_approve_done_message
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_approve_done_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_approve_subtitle
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_approve_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_closed_button
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_closed_message
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_closed_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_closed_typed
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_comment_optional
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_delegate_confirm
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_delegate_done_message
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_delegate_done_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_delegate_error
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_delegate_self
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_delegate_subtitle
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_delegate_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_done
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_failure_conflict_message
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_failure_conflict_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_failure_forbidden
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_failure_offline
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_failure_other
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_failure_reload
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_reject_confirm
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_reject_done_message
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_reject_done_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_reject_error
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_reject_reason
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_reject_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_reject_warning
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_send_back_comment
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_send_back_comment_error
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_send_back_done_message
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_send_back_done_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_send_back_stage_error
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_send_back_stage_item
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_send_back_subtitle
import com.edmsplus.mobile.feature.workflows.resources.wf_sheet_send_back_title
import org.jetbrains.compose.resources.stringResource

/** The sheet for whichever decision is open: C3 approve, C4 reject, C5 send back, C6 delegate. */
@Composable
fun DecisionSheet(
    sheetState: DecisionSheetState,
    workflow: Workflow,
    people: LoadState<List<Person>>,
    me: UserNo?,
    onAction: (WorkflowDetailAction) -> Unit,
) {
    // If the workflow moved on under the open sheet, show the conflict instead of a live Submit.
    val sheet = if (sheetState.isStale(workflow) && !sheetState.isBusy) {
        sheetState.copy(status = SheetStatus.Failed(SubmitFailure.Conflict))
    } else {
        sheetState
    }
    val done = sheet.isFinished
    when (sheet.kind) {
        DecisionKind.Approve -> SheetFrame(
            title = stringResource(Res.string.wf_sheet_approve_title),
            subtitle = stringResource(Res.string.wf_sheet_approve_subtitle, workflow.title, sheet.stageName),
            sheet = sheet,
            confirmLabel = stringResource(Res.string.wf_action_approve),
            doneTitle = stringResource(Res.string.wf_sheet_approve_done_title),
            doneMessage = stringResource(Res.string.wf_sheet_approve_done_message),
            onAction = onAction,
        ) {
            CommentField(sheet, stringResource(Res.string.wf_sheet_comment_optional), null, onAction)
        }
        DecisionKind.Reject -> SheetFrame(
            title = stringResource(Res.string.wf_sheet_reject_title),
            subtitle = workflow.title,
            sheet = sheet,
            confirmLabel = stringResource(Res.string.wf_sheet_reject_confirm),
            confirmStyle = ButtonStyle.Danger,
            doneTitle = stringResource(Res.string.wf_sheet_reject_done_title),
            doneMessage = stringResource(Res.string.wf_sheet_reject_done_message),
            onAction = onAction,
        ) {
            InfoBanner(stringResource(Res.string.wf_sheet_reject_warning), tone = Tone.Warning)
            CommentField(
                sheet,
                stringResource(Res.string.wf_sheet_reject_reason),
                sheet.fieldErrors["comment"]?.let { stringResource(Res.string.wf_sheet_reject_error) },
                onAction,
            )
        }
        DecisionKind.SendBack -> SheetFrame(
            title = stringResource(Res.string.wf_sheet_send_back_title),
            subtitle = stringResource(Res.string.wf_sheet_send_back_subtitle),
            sheet = sheet,
            confirmLabel = stringResource(Res.string.wf_action_send_back),
            doneTitle = stringResource(Res.string.wf_sheet_send_back_done_title),
            doneMessage = stringResource(Res.string.wf_sheet_send_back_done_message),
            onAction = onAction,
        ) {
            EarlierStages(sheet, onAction)
            CommentField(
                sheet,
                stringResource(Res.string.wf_sheet_send_back_comment),
                sheet.fieldErrors["comment"]?.let { stringResource(Res.string.wf_sheet_send_back_comment_error) },
                onAction,
            )
        }
        DecisionKind.Delegate -> DelegateSheet(sheet, people, me, done, onAction)
    }
}

@Composable
private fun SheetFrame(
    title: String,
    subtitle: String?,
    sheet: DecisionSheetState,
    confirmLabel: String,
    doneTitle: String,
    doneMessage: String,
    onAction: (WorkflowDetailAction) -> Unit,
    confirmStyle: ButtonStyle = ButtonStyle.Primary,
    scrollable: Boolean = true,
    form: @Composable ColumnScope.() -> Unit,
) {
    EdmsBottomSheet(
        onDismiss = { onAction(WorkflowDetailAction.DismissSheet) },
        title = title,
        subtitle = subtitle.takeIf { !sheet.isFinished },
        scrollable = scrollable,
    ) {
        if (sheet.status is SheetStatus.Done) {
            DoneBody(doneTitle, doneMessage) { onAction(WorkflowDetailAction.DismissSheet) }
        } else if (sheet.status is SheetStatus.Closed) {
            ClosedBody(sheet.comment) { onAction(WorkflowDetailAction.DismissSheet) }
        } else {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
            ) {
                (sheet.status as? SheetStatus.Failed)?.let { FailureBanner(it.failure, onAction) }
                form()
                EdmsButton(
                    confirmLabel,
                    onClick = { onAction(WorkflowDetailAction.Submit) },
                    modifier = Modifier.fillMaxWidth(),
                    style = confirmStyle,
                    loading = sheet.isBusy,
                    // After a conflict the typed text stays, but sending again would only conflict again until reloaded.
                    enabled = (sheet.status as? SheetStatus.Failed)?.failure != SubmitFailure.Conflict,
                )
            }
        }
    }
}

@Composable
private fun DoneBody(title: String, message: String, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        Icon(EdmsIcons.CircleCheck, contentDescription = null, tint = EdmsTheme.colors.tone(Tone.Success).content, modifier = Modifier.size(48.dp))
        Text(title, style = EdmsTheme.typography.heading, color = EdmsTheme.colors.text, textAlign = TextAlign.Center)
        Text(message, style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted, textAlign = TextAlign.Center)
        EdmsButton(stringResource(Res.string.wf_sheet_done), onClick = onDone, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ClosedBody(typed: String, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        InfoBanner(
            text = stringResource(Res.string.wf_sheet_closed_message),
            tone = Tone.Warning,
            title = stringResource(Res.string.wf_sheet_closed_title),
        )
        if (typed.isNotBlank()) {
            Text(stringResource(Res.string.wf_sheet_closed_typed), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
            SelectionContainer { Text(typed, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text) }
        }
        EdmsButton(stringResource(Res.string.wf_sheet_closed_button), onClick = onClose, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun FailureBanner(failure: SubmitFailure, onAction: (WorkflowDetailAction) -> Unit) {
    when (failure) {
        SubmitFailure.Conflict -> InfoBanner(
            text = stringResource(Res.string.wf_sheet_failure_conflict_message),
            tone = Tone.Warning,
            title = stringResource(Res.string.wf_sheet_failure_conflict_title),
            actionLabel = stringResource(Res.string.wf_sheet_failure_reload),
            onAction = { onAction(WorkflowDetailAction.Reload) },
        )
        SubmitFailure.Forbidden -> InfoBanner(stringResource(Res.string.wf_sheet_failure_forbidden), tone = Tone.Danger)
        SubmitFailure.Offline -> InfoBanner(stringResource(Res.string.wf_sheet_failure_offline), tone = Tone.Warning)
        SubmitFailure.Other -> InfoBanner(stringResource(Res.string.wf_sheet_failure_other), tone = Tone.Danger)
    }
}

@Composable
private fun CommentField(sheet: DecisionSheetState, label: String, error: String?, onAction: (WorkflowDetailAction) -> Unit) {
    EdmsTextArea(
        value = sheet.comment,
        onValueChange = { onAction(WorkflowDetailAction.CommentChanged(it)) },
        label = label,
        error = error,
        minLines = 3,
        maxLength = 500,
        enabled = !sheet.isBusy,
    )
}

/** The stages before the current one, as radio rows with who decided there. Not offered on stage 1. */
@Composable
private fun EarlierStages(sheet: DecisionSheetState, onAction: (WorkflowDetailAction) -> Unit) {
    Column(Modifier.selectableGroup()) {
        sheet.sendBackOptions.forEach { stage ->
            EdmsRadioRow(
                title = stringResource(Res.string.wf_sheet_send_back_stage_item, stage.no, stage.name),
                subtitle = stage.actors,
                selected = sheet.sendBackTo == stage.no,
                onClick = { onAction(WorkflowDetailAction.SendBackStageSelected(stage.no)) },
                enabled = !sheet.isBusy,
            )
        }
    }
    sheet.fieldErrors["toStage"]?.let {
        Text(stringResource(Res.string.wf_sheet_send_back_stage_error), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.tone(Tone.Danger).content)
    }
}

@Composable
private fun DelegateSheet(
    sheet: DecisionSheetState,
    people: LoadState<List<Person>>,
    me: UserNo?,
    done: Boolean,
    onAction: (WorkflowDetailAction) -> Unit,
) {
    SheetFrame(
        title = stringResource(Res.string.wf_sheet_delegate_title),
        subtitle = stringResource(Res.string.wf_sheet_delegate_subtitle),
        sheet = sheet,
        confirmLabel = stringResource(Res.string.wf_sheet_delegate_confirm),
        doneTitle = stringResource(Res.string.wf_sheet_delegate_done_title),
        doneMessage = stringResource(Res.string.wf_sheet_delegate_done_message),
        onAction = onAction,
        // The picker scrolls itself, so it must not sit inside a scrolling sheet.
        scrollable = done,
    ) {
        when (people) {
            LoadState.Loading -> ListSkeleton(Modifier.height(240.dp), rows = 4)
            is LoadState.Failed -> DataErrorState(people.error, onRetry = { onAction(WorkflowDetailAction.RetryPeople) })
            is LoadState.Content -> PersonPicker(
                people = people.value.map { it.toUi() },
                selectedIds = setOfNotNull(sheet.delegateTo?.value?.toString()),
                onSelectionChange = { ids -> onAction(WorkflowDetailAction.DelegateSelected(ids.firstOrNull()?.toLongOrNull()?.let(::UserNo))) },
                modifier = Modifier.height(280.dp),
                multiSelect = false,
                disabledIds = setOfNotNull(me?.value?.toString()),
                disabledReason = stringResource(Res.string.wf_sheet_delegate_self),
            )
        }
        sheet.fieldErrors["to"]?.let {
            Text(stringResource(Res.string.wf_sheet_delegate_error), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.tone(Tone.Danger).content)
        }
        CommentField(sheet, stringResource(Res.string.wf_sheet_comment_optional), null, onAction)
    }
}
