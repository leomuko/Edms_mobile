package com.edmsplus.mobile.feature.workflows.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.MenuAction
import com.edmsplus.mobile.core.designsystem.components.OverflowMenu
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.workflows.Workflow
import com.edmsplus.mobile.core.domain.workflows.WorkflowType
import com.edmsplus.mobile.core.domain.workflows.canSendBack
import com.edmsplus.mobile.feature.workflows.detail.components.DecisionSheet
import com.edmsplus.mobile.feature.workflows.detail.components.DescriptionSection
import com.edmsplus.mobile.feature.workflows.detail.components.DocumentsSection
import com.edmsplus.mobile.feature.workflows.detail.components.HistorySection
import com.edmsplus.mobile.feature.workflows.detail.components.ProgressSection
import com.edmsplus.mobile.feature.workflows.detail.components.WorkflowHeader
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_action_approve
import com.edmsplus.mobile.feature.workflows.resources.wf_action_delegate
import com.edmsplus.mobile.feature.workflows.resources.wf_action_more
import com.edmsplus.mobile.feature.workflows.resources.wf_action_reject
import com.edmsplus.mobile.feature.workflows.resources.wf_action_review_sign
import com.edmsplus.mobile.feature.workflows.resources.wf_action_send_back
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_needed_sign_title
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_needed_title
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_title
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_waiting_on
import kotlin.time.Clock
import org.jetbrains.compose.resources.stringResource

@Composable
fun WorkflowDetailScreen(
    state: WorkflowDetailUiState,
    onAction: (WorkflowDetailAction) -> Unit,
    onBack: () -> Unit,
    onOpenFile: (FileId) -> Unit,
    onReviewAndSign: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val workflow = (state.workflow as? LoadState.Content)?.value
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(title = stringResource(Res.string.wf_detail_title), onBack = onBack) },
        bottomBar = {
            if (workflow != null && workflow.viewer.awaitingAction) ActionBar(workflow, onAction, onReviewAndSign)
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        StateHost(
            state = state.workflow,
            onRetry = { onAction(WorkflowDetailAction.Retry) },
            modifier = Modifier.fillMaxSize().padding(padding),
            skeleton = { DetailSkeleton() },
        ) { loaded ->
            DetailContent(loaded, state, onAction, onOpenFile)
        }
    }
    val sheet = state.sheet
    if (sheet != null && workflow != null) DecisionSheet(sheet, workflow, state.people, state.me, onAction)
}

@Composable
private fun DetailContent(
    workflow: Workflow,
    state: WorkflowDetailUiState,
    onAction: (WorkflowDetailAction) -> Unit,
    onOpenFile: (FileId) -> Unit,
) {
    val formatter = remember { RelativeDateFormatter() }
    val now = remember(workflow) { Clock.System.now() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
    ) {
        item("header") { WorkflowHeader(workflow, now, Modifier.padding(horizontal = EdmsTheme.spacing.lg)) }
        if (workflow.viewer.awaitingAction) {
            item("needed") { NeededBanner(workflow, Modifier.padding(horizontal = EdmsTheme.spacing.lg)) }
        }
        item("description") {
            DescriptionSection(workflow.description, state.descriptionExpanded, { onAction(WorkflowDetailAction.ToggleDescription) })
        }
        item("documents") { DocumentsSection(workflow, onOpenFile) }
        item("progress") { ProgressSection(workflow, formatter) }
        item("history") {
            HistorySection(workflow.events, state.historyExpanded, formatter, { onAction(WorkflowDetailAction.ShowAllHistory) })
        }
    }
}

@Composable
private fun NeededBanner(workflow: Workflow, modifier: Modifier) {
    val signing = workflow.type == WorkflowType.ESIGN && workflow.documentsNeedingMySignature.isNotEmpty()
    InfoBanner(
        title = stringResource(if (signing) Res.string.wf_detail_needed_sign_title else Res.string.wf_detail_needed_title),
        text = stringResource(Res.string.wf_detail_waiting_on, workflow.owner.name, workflow.currentStage?.name.orEmpty()),
        modifier = modifier,
        tone = Tone.Warning,
    )
}

/** Only shown on the user's turn. Reject sits next to the primary action; the rest are in the menu. */
@Composable
private fun ActionBar(workflow: Workflow, onAction: (WorkflowDetailAction) -> Unit, onReviewAndSign: () -> Unit) {
    val signing = workflow.type == WorkflowType.ESIGN && workflow.documentsNeedingMySignature.isNotEmpty()
    val sendBack = stringResource(Res.string.wf_action_send_back)
    val delegate = stringResource(Res.string.wf_action_delegate)
    val menu = buildList {
        if (workflow.canSendBack()) add(MenuAction(sendBack, { onAction(WorkflowDetailAction.OpenSheet(DecisionKind.SendBack)) }, EdmsIcons.Undo2))
        add(MenuAction(delegate, { onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Delegate)) }, EdmsIcons.UserPlus))
    }
    BottomActionBar {
        EdmsButton(
            text = stringResource(Res.string.wf_action_reject),
            onClick = { onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Reject)) },
            style = ButtonStyle.Secondary,
        )
        if (signing) {
            EdmsButton(
                stringResource(Res.string.wf_action_review_sign),
                onClick = onReviewAndSign,
                modifier = Modifier.weight(1f),
                leadingIcon = EdmsIcons.Signature,
            )
        } else {
            EdmsButton(
                stringResource(Res.string.wf_action_approve),
                onClick = { onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Approve)) },
                modifier = Modifier.weight(1f),
            )
        }
        OverflowMenu(menu, contentDescription = stringResource(Res.string.wf_action_more))
    }
}
