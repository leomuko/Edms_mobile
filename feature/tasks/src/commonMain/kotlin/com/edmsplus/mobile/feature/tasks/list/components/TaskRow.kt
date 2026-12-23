package com.edmsplus.mobile.feature.tasks.list.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.CheckCircle
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.tasks.label
import com.edmsplus.mobile.feature.tasks.resources.Res
import com.edmsplus.mobile.feature.tasks.resources.tasks_all_day
import com.edmsplus.mobile.feature.tasks.resources.tasks_complete_label
import com.edmsplus.mobile.feature.tasks.resources.tasks_reopen_label
import com.edmsplus.mobile.feature.tasks.tone
import org.jetbrains.compose.resources.stringResource

/**
 * One task in a list. [showDay] adds the day to the due text; sections that already name the day show the time only.
 */
@Composable
fun TaskRow(
    task: Task,
    overdue: Boolean,
    me: UserNo?,
    showDay: Boolean,
    formatter: RelativeDateFormatter,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
) {
    val colors = EdmsTheme.colors
    val toggleLabel = stringResource(
        if (task.isDone) Res.string.tasks_reopen_label else Res.string.tasks_complete_label,
        task.title,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.xs),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
    ) {
        CheckCircle(checked = task.isDone, onCheckedChange = { onToggle() }, label = toggleLabel, enabled = !busy)
        Column(
            modifier = Modifier.weight(1f).padding(vertical = EdmsTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                task.title,
                style = EdmsTheme.typography.subheading,
                color = if (task.isDone) colors.textMuted else colors.text,
                textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (task.description.isNotBlank()) {
                Text(
                    task.description,
                    style = EdmsTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
            ) {
                dueText(task, showDay, formatter)?.let { due ->
                    Text(
                        due,
                        style = EdmsTheme.typography.label,
                        color = if (overdue) colors.danger.content else colors.textMuted,
                    )
                }
                PriorityDot(task)
            }
        }
        val assignee = task.assignees.firstOrNull { it.userNo != me }
        if (assignee != null) {
            Avatar(
                person = assignee.toUi(),
                modifier = Modifier.padding(top = EdmsTheme.spacing.md),
                size = 28.dp,
            )
        }
    }
}

@Composable
private fun PriorityDot(task: Task) {
    val tint = EdmsTheme.colors.tone(task.priority.tone())
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.size(8.dp).clip(CircleShape).background(tint.content)) {}
        Text(task.priority.label(), style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
    }
}

@Composable
private fun dueText(task: Task, showDay: Boolean, formatter: RelativeDateFormatter): String? {
    val due = task.dueAt ?: return null
    return when {
        showDay && task.allDay -> DateText.date(due)
        showDay -> formatter.format(due)
        task.allDay -> stringResource(Res.string.tasks_all_day)
        else -> DateText.time(due)
    }
}
