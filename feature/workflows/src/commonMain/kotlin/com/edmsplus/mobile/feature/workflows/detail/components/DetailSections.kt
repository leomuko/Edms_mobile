package com.edmsplus.mobile.feature.workflows.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.AttachmentStatus
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.LabelValue
import com.edmsplus.mobile.core.designsystem.components.PriorityTag
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StageTimeline
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.workflows.Workflow
import com.edmsplus.mobile.core.domain.workflows.WorkflowEvent
import com.edmsplus.mobile.core.ui.AttachmentItem
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.workflows.detail.TimeLeft
import com.edmsplus.mobile.feature.workflows.detail.TimeUnitLeft
import com.edmsplus.mobile.feature.workflows.detail.timeLeft
import com.edmsplus.mobile.feature.workflows.detail.toStageUi
import com.edmsplus.mobile.feature.workflows.isOverdue
import com.edmsplus.mobile.feature.workflows.label
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_days_late
import com.edmsplus.mobile.feature.workflows.resources.wf_days_left
import com.edmsplus.mobile.feature.workflows.resources.wf_department_type
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_created
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_department
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_description
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_documents
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_due
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_due_value
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_history
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_owner
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_progress
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_reference
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_show_all_history
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_show_less
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_show_more
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_signature_needed
import com.edmsplus.mobile.feature.workflows.resources.wf_detail_signed
import com.edmsplus.mobile.feature.workflows.resources.wf_hours_late
import com.edmsplus.mobile.feature.workflows.resources.wf_hours_left
import com.edmsplus.mobile.feature.workflows.resources.wf_minutes_late
import com.edmsplus.mobile.feature.workflows.resources.wf_minutes_left
import com.edmsplus.mobile.feature.workflows.resources.wf_no_due_date
import com.edmsplus.mobile.feature.workflows.toLevel
import com.edmsplus.mobile.feature.workflows.tone
import kotlin.time.Instant
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val LONG_DESCRIPTION = 160
const val HISTORY_PREVIEW = 5

@Composable
fun WorkflowHeader(workflow: Workflow, now: Instant, modifier: Modifier = Modifier) {
    EdmsCard(modifier.fillMaxWidth()) {
        Text(
            workflow.title,
            style = EdmsTheme.typography.heading,
            color = EdmsTheme.colors.text,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            Modifier.padding(top = EdmsTheme.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPill(workflow.status.label(), tone = workflow.status.tone())
            PriorityTag(workflow.priority.toLevel())
        }
        Text(
            stringResource(Res.string.wf_department_type, workflow.department, workflow.type.label()),
            style = EdmsTheme.typography.bodySmall,
            color = EdmsTheme.colors.textMuted,
            modifier = Modifier.padding(top = EdmsTheme.spacing.sm),
        )
        EdmsDivider(Modifier.padding(vertical = EdmsTheme.spacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            LabelValue(stringResource(Res.string.wf_detail_reference)) { Value(workflow.reference) }
            LabelValue(stringResource(Res.string.wf_detail_owner)) {
                Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(workflow.owner.toUi(), size = 24.dp)
                    Value(workflow.owner.name)
                }
            }
            LabelValue(stringResource(Res.string.wf_detail_department)) { Value(workflow.department) }
            LabelValue(stringResource(Res.string.wf_detail_created)) { Value(DateText.date(workflow.createdAt)) }
            LabelValue(stringResource(Res.string.wf_detail_due)) { DueValue(workflow, now) }
        }
    }
}

@Composable
private fun DueValue(workflow: Workflow, now: Instant) {
    val due = workflow.dueAt
    if (due == null) {
        Value(stringResource(Res.string.wf_no_due_date))
        return
    }
    // A closed workflow has no time left to report.
    val text = if (workflow.status.isOpen) {
        stringResource(Res.string.wf_detail_due_value, DateText.dateTime(due), timeLeft(due, now).label())
    } else {
        DateText.dateTime(due)
    }
    Text(
        text,
        style = EdmsTheme.typography.body,
        color = if (workflow.isOverdue(now)) EdmsTheme.colors.tone(Tone.Danger).content else EdmsTheme.colors.text,
    )
}

@Composable
private fun TimeLeft.label(): String = when (unit) {
    TimeUnitLeft.Days -> pluralStringResource(if (late) Res.plurals.wf_days_late else Res.plurals.wf_days_left, amount, amount)
    TimeUnitLeft.Hours -> stringResource(if (late) Res.string.wf_hours_late else Res.string.wf_hours_left, amount)
    TimeUnitLeft.Minutes -> stringResource(if (late) Res.string.wf_minutes_late else Res.string.wf_minutes_left, amount)
}

@Composable
private fun Value(text: String) = Text(text, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)

@Composable
fun DescriptionSection(text: String, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    if (text.isBlank()) return
    Column(modifier.fillMaxWidth()) {
        SectionHeader(stringResource(Res.string.wf_detail_description), Modifier.padding(horizontal = EdmsTheme.spacing.lg))
        Text(
            text,
            style = EdmsTheme.typography.body,
            color = EdmsTheme.colors.text,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
        )
        if (text.length > LONG_DESCRIPTION) {
            EdmsButton(
                stringResource(if (expanded) Res.string.wf_detail_show_less else Res.string.wf_detail_show_more),
                onClick = onToggle,
                style = ButtonStyle.Text,
                modifier = Modifier.padding(horizontal = EdmsTheme.spacing.sm),
            )
        }
    }
}

@Composable
fun DocumentsSection(workflow: Workflow, onOpen: (FileId) -> Unit, modifier: Modifier = Modifier) {
    if (workflow.attachments.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        SectionHeader(stringResource(Res.string.wf_detail_documents), Modifier.padding(horizontal = EdmsTheme.spacing.lg))
        Column(Modifier.padding(horizontal = EdmsTheme.spacing.lg), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            val needed = AttachmentStatus(stringResource(Res.string.wf_detail_signature_needed), Tone.Warning)
            val signed = AttachmentStatus(stringResource(Res.string.wf_detail_signed), Tone.Success)
            workflow.attachments.forEach { document ->
                AttachmentItem(
                    attachment = document.file,
                    onClick = { onOpen(document.file.fileId) },
                    status = when {
                        document.needsSignature && document.signed -> signed
                        document.needsSignature -> needed
                        else -> null
                    },
                )
            }
        }
    }
}

@Composable
fun ProgressSection(workflow: Workflow, formatter: RelativeDateFormatter, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        SectionHeader(stringResource(Res.string.wf_detail_progress), Modifier.padding(horizontal = EdmsTheme.spacing.lg))
        StageTimeline(workflow.toStageUi(formatter), Modifier.padding(horizontal = EdmsTheme.spacing.lg))
    }
}

@Composable
fun HistorySection(
    events: List<WorkflowEvent>,
    expanded: Boolean,
    formatter: RelativeDateFormatter,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (events.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        SectionHeader(stringResource(Res.string.wf_detail_history), Modifier.padding(horizontal = EdmsTheme.spacing.lg))
        Column(Modifier.padding(horizontal = EdmsTheme.spacing.lg), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
            (if (expanded) events else events.take(HISTORY_PREVIEW)).forEach { event ->
                Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md), verticalAlignment = Alignment.Top) {
                    Avatar(event.actor.toUi(), size = 32.dp)
                    Column(Modifier.weight(1f)) {
                        Text("${event.actor.name} ${event.text}", style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)
                        Text(formatter.format(event.at), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
                    }
                }
            }
        }
        if (!expanded && events.size > HISTORY_PREVIEW) {
            EdmsButton(
                stringResource(Res.string.wf_detail_show_all_history, events.size),
                onClick = onShowAll,
                style = ButtonStyle.Text,
                modifier = Modifier.padding(horizontal = EdmsTheme.spacing.sm),
            )
        }
    }
}
