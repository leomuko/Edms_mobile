package com.edmsplus.mobile.feature.tasks.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.MonthCalendar
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.isCompactHeight
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.feature.tasks.TaskRules
import com.edmsplus.mobile.feature.tasks.list.components.TaskRow
import com.edmsplus.mobile.feature.tasks.resources.Res
import com.edmsplus.mobile.feature.tasks.resources.tasks_add_for_day
import com.edmsplus.mobile.feature.tasks.resources.tasks_month_no_tasks
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

/** E4: the month grid with priority dots, and the tasks of the tapped day below it. */
@Composable
internal fun TaskMonthBody(
    state: TasksUiState,
    onAction: (TasksAction) -> Unit,
    zone: TimeZone,
    toolbar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pinned = !isCompactHeight()
    val formatter = remember { RelativeDateFormatter() }
    val list = (state.tasks as? LoadState.Content)?.value
    val items = list?.items.orEmpty()
    val markers = remember(items) { TaskRules.monthMarkers(items, zone) }
    val selected = state.selectedDate
    val dayTasks = remember(items, selected) { selected?.let { TaskRules.tasksOn(items, it, zone) }.orEmpty() }

    LazyColumn(modifier, contentPadding = PaddingValues(bottom = 96.dp)) {
        toolbarItem(pinned, toolbar)
        if (list == null) {
            item(key = "state") {
                StateHost(
                    state = state.tasks,
                    onRetry = { onAction(TasksAction.Retry) },
                    modifier = Modifier.fillParentMaxHeight(if (pinned) 0.7f else 1f).fillMaxWidth(),
                ) {}
            }
            return@LazyColumn
        }
        item(key = "calendar") {
            MonthCalendar(
                year = state.monthYear,
                month = state.monthNumber,
                today = state.today,
                selected = selected,
                markers = markers,
                onDateClick = { onAction(TasksAction.SelectDate(it)) },
                onPreviousMonth = { onAction(TasksAction.PreviousMonth) },
                onNextMonth = { onAction(TasksAction.NextMonth) },
                onToday = { onAction(TasksAction.ThisMonth) },
                modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
            )
        }
        if (selected != null) {
            item(key = "day-header") {
                SectionHeader(DateText.date(selected), Modifier.padding(horizontal = EdmsTheme.spacing.lg))
            }
            if (dayTasks.isEmpty()) {
                item(key = "day-empty") {
                    Text(
                        stringResource(Res.string.tasks_month_no_tasks),
                        modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm),
                        style = EdmsTheme.typography.body,
                        color = EdmsTheme.colors.textMuted,
                    )
                }
            }
            items(dayTasks, key = { it.id.value }) { task ->
                TaskRow(
                    task = task,
                    overdue = TaskRules.isOverdue(task, state.now, zone),
                    me = state.me,
                    showDay = false,
                    formatter = formatter,
                    onToggle = { onAction(if (task.isDone) TasksAction.Undo(task.id) else TasksAction.Complete(task)) },
                    onClick = { onAction(TasksAction.OpenTask(task.id)) },
                    busy = task.id in state.completing,
                    modifier = Modifier.animateItem(),
                )
            }
            item(key = "day-add") {
                Column(Modifier.padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm)) {
                    EdmsButton(
                        text = stringResource(Res.string.tasks_add_for_day, DateText.date(selected)),
                        onClick = { onAction(TasksAction.AddForDate(selected)) },
                        style = ButtonStyle.Secondary,
                        leadingIcon = EdmsIcons.Plus,
                    )
                }
            }
        }
    }
}
