package com.edmsplus.mobile.feature.home.home.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.CheckCircle
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.feature.home.common.latenessOf
import com.edmsplus.mobile.feature.home.common.text
import com.edmsplus.mobile.feature.home.home.TaskDue
import com.edmsplus.mobile.feature.home.home.dueStatus
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_no_tasks_today
import com.edmsplus.mobile.feature.home.resources.home_task_all_day
import com.edmsplus.mobile.feature.home.resources.home_task_complete
import com.edmsplus.mobile.feature.home.resources.home_task_due_at
import com.edmsplus.mobile.feature.home.resources.home_todays_tasks
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TodaysTasksSection(
    state: LoadState<List<Task>>,
    completing: Set<TaskId>,
    now: Instant,
    zone: TimeZone,
    onRetry: () -> Unit,
    onOpen: (Task) -> Unit,
    onComplete: (Task) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SectionHeader(stringResource(Res.string.home_todays_tasks))
        SectionContent(state, onRetry) { tasks ->
            if (tasks.isEmpty()) {
                EdmsCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.home_no_tasks_today), style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted)
                }
            } else {
                EdmsCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    tasks.forEachIndexed { index, task ->
                        if (index > 0) EdmsDivider()
                        TaskRow(task, task.id in completing, task.dueStatus(now, zone), now, zone, { onOpen(task) }, { onComplete(task) })
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: Task,
    completing: Boolean,
    due: TaskDue,
    now: Instant,
    zone: TimeZone,
    onOpen: () -> Unit,
    onComplete: () -> Unit,
) {
    val colors = EdmsTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = EdmsTheme.spacing.xs, end = EdmsTheme.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs),
    ) {
        CheckCircle(
            checked = completing,
            onCheckedChange = { onComplete() },
            label = stringResource(Res.string.home_task_complete, task.title),
            enabled = !completing,
        )
        Column(Modifier.weight(1f).padding(vertical = EdmsTheme.spacing.sm)) {
            Text(task.title, style = EdmsTheme.typography.bodyStrong, color = colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val dueAt = task.dueAt
            val label = when (due) {
                TaskDue.None -> null
                is TaskDue.AllDay -> if (due.overdue && dueAt != null) latenessOf(dueAt, now, zone).text() else stringResource(Res.string.home_task_all_day)
                is TaskDue.At -> if (due.overdue) latenessOf(due.at, now, zone).text() else stringResource(Res.string.home_task_due_at, DateText.time(due.at, zone))
            }
            if (label != null) {
                Text(label, style = EdmsTheme.typography.label, color = if (due.isOverdue) colors.danger.content else colors.textMuted)
            }
        }
    }
}
