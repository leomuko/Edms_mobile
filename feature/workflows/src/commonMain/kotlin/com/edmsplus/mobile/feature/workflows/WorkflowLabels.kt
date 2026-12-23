package com.edmsplus.mobile.feature.workflows

import androidx.compose.runtime.Composable
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.PriorityLevel
import com.edmsplus.mobile.core.domain.workflows.ActorDecision
import com.edmsplus.mobile.core.domain.workflows.Workflow
import com.edmsplus.mobile.core.domain.workflows.WorkflowPriority
import com.edmsplus.mobile.core.domain.workflows.WorkflowStatus
import com.edmsplus.mobile.core.domain.workflows.WorkflowType
import com.edmsplus.mobile.feature.workflows.resources.*
import com.edmsplus.mobile.feature.workflows.resources.Res
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

@Composable
fun WorkflowStatus.label(): String = stringResource(
    when (this) {
        WorkflowStatus.DRAFT -> Res.string.wf_status_draft
        WorkflowStatus.PENDING -> Res.string.wf_status_pending
        WorkflowStatus.IN_PROGRESS -> Res.string.wf_status_in_progress
        WorkflowStatus.SENT_BACK -> Res.string.wf_status_sent_back
        WorkflowStatus.OVERDUE -> Res.string.wf_status_overdue
        WorkflowStatus.COMPLETED -> Res.string.wf_status_completed
        WorkflowStatus.REJECTED -> Res.string.wf_status_rejected
        WorkflowStatus.CANCELLED -> Res.string.wf_status_cancelled
    },
)

fun WorkflowStatus.tone(): Tone = when (this) {
    WorkflowStatus.DRAFT, WorkflowStatus.CANCELLED -> Tone.Neutral
    WorkflowStatus.PENDING, WorkflowStatus.IN_PROGRESS -> Tone.Info
    WorkflowStatus.SENT_BACK -> Tone.Warning
    WorkflowStatus.OVERDUE, WorkflowStatus.REJECTED -> Tone.Danger
    WorkflowStatus.COMPLETED -> Tone.Success
}

@Composable
fun WorkflowType.label(): String =
    stringResource(if (this == WorkflowType.APPROVAL) Res.string.wf_type_approval else Res.string.wf_type_esign)

@Composable
fun WorkflowPriority.label(): String = stringResource(
    when (this) {
        WorkflowPriority.LOW -> Res.string.wf_priority_low
        WorkflowPriority.MEDIUM -> Res.string.wf_priority_medium
        WorkflowPriority.HIGH -> Res.string.wf_priority_high
    },
)

fun WorkflowPriority.toLevel(): PriorityLevel = when (this) {
    WorkflowPriority.LOW -> PriorityLevel.Low
    WorkflowPriority.MEDIUM -> PriorityLevel.Normal
    WorkflowPriority.HIGH -> PriorityLevel.High
}

@Composable
fun ActorDecision.label(): String = stringResource(
    when (this) {
        ActorDecision.PENDING -> Res.string.wf_decision_pending
        ActorDecision.APPROVED -> Res.string.wf_decision_approved
        ActorDecision.REJECTED -> Res.string.wf_decision_rejected
        ActorDecision.SENT_BACK -> Res.string.wf_decision_sent_back
        ActorDecision.DELEGATED -> Res.string.wf_decision_delegated
        ActorDecision.SIGNED -> Res.string.wf_decision_signed
    },
)

fun ActorDecision.tone(): Tone = when (this) {
    ActorDecision.PENDING -> Tone.Neutral
    ActorDecision.APPROVED, ActorDecision.SIGNED -> Tone.Success
    ActorDecision.REJECTED -> Tone.Danger
    ActorDecision.SENT_BACK, ActorDecision.DELEGATED -> Tone.Warning
}

/** "Stage 2 of 4: Finance review", or null when no stage is being worked on. */
@Composable
fun Workflow.stageLine(): String? = currentStage?.let {
    stringResource(Res.string.wf_stage_line, it.no, stages.size, it.name)
}

/** "Due in 5 min", "Overdue · 12 Dec", or "Created 3 days ago" once the workflow is closed. */
@Composable
fun Workflow.dueLine(formatter: RelativeDateFormatter, now: Instant): String {
    val due = dueAt
    return when {
        !status.isOpen -> stringResource(Res.string.wf_created_relative, formatter.format(createdAt).lowercaseWord())
        due == null -> stringResource(Res.string.wf_no_due_date)
        due < now -> stringResource(Res.string.wf_overdue_since, formatter.format(due))
        else -> stringResource(Res.string.wf_due_relative, formatter.format(due).lowercaseWord())
    }
}

fun Workflow.isOverdue(now: Instant): Boolean = status == WorkflowStatus.OVERDUE || (status.isOpen && dueAt?.let { it < now } == true)

/** "In 5 min" reads as "in 5 min" inside a sentence; dates such as "12 Dec" stay as they are. */
private fun String.lowercaseWord(): String = if (firstOrNull()?.isLetter() == true) replaceFirstChar { it.lowercase() } else this
