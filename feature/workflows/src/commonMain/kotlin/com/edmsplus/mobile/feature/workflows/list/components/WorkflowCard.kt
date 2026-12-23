package com.edmsplus.mobile.feature.workflows.list.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.PriorityTag
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.workflows.Workflow
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.workflows.dueLine
import com.edmsplus.mobile.feature.workflows.isOverdue
import com.edmsplus.mobile.feature.workflows.label
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_attachments_count
import com.edmsplus.mobile.feature.workflows.resources.wf_department_type
import com.edmsplus.mobile.feature.workflows.stageLine
import com.edmsplus.mobile.feature.workflows.toLevel
import com.edmsplus.mobile.feature.workflows.tone
import kotlin.time.Instant
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** One workflow in the list: what it is, where it is, who owns it and when it is due. */
@Composable
fun WorkflowCard(
    workflow: Workflow,
    formatter: RelativeDateFormatter,
    now: Instant,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val overdue = workflow.isOverdue(now)
    EdmsCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
                Text(
                    workflow.title,
                    style = EdmsTheme.typography.subheading,
                    color = EdmsTheme.colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(Res.string.wf_department_type, workflow.department, workflow.type.label()),
                    style = EdmsTheme.typography.bodySmall,
                    color = EdmsTheme.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                workflow.stageLine()?.let {
                    Text(it, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Avatar(workflow.owner.toUi(), size = 32.dp)
        }
        Spacer(Modifier.size(EdmsTheme.spacing.md))
        Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            StatusPill(workflow.status.label(), tone = workflow.status.tone())
            PriorityTag(workflow.priority.toLevel())
        }
        Spacer(Modifier.size(EdmsTheme.spacing.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                workflow.dueLine(formatter, now),
                style = EdmsTheme.typography.bodySmall,
                color = if (overdue) EdmsTheme.colors.tone(Tone.Danger).content else EdmsTheme.colors.textMuted,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (workflow.attachments.isNotEmpty()) {
                val description = pluralStringResource(Res.plurals.wf_attachments_count, workflow.attachments.size, workflow.attachments.size)
                Row(
                    modifier = Modifier.semantics { contentDescription = description }.clearAndSetSemantics { contentDescription = description },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(EdmsIcons.Paperclip, contentDescription = null, tint = EdmsTheme.colors.textMuted, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(EdmsTheme.spacing.xs))
                    Text("${workflow.attachments.size}", style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
                }
            }
        }
    }
}
