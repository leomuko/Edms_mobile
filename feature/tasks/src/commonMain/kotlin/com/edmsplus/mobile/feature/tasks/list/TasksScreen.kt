package com.edmsplus.mobile.feature.tasks.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ChipItem
import com.edmsplus.mobile.core.designsystem.components.CountBadge
import com.edmsplus.mobile.core.designsystem.components.EdmsFab
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSearchField
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.FilterChipRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.isCompactHeight
import com.edmsplus.mobile.core.domain.tasks.TaskView
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.feature.tasks.GroupKey
import com.edmsplus.mobile.feature.tasks.TaskGrouping
import com.edmsplus.mobile.feature.tasks.TaskRules
import com.edmsplus.mobile.feature.tasks.label
import com.edmsplus.mobile.feature.tasks.list.components.TaskRow
import com.edmsplus.mobile.feature.tasks.previewTasksState
import com.edmsplus.mobile.feature.tasks.resources.Res
import com.edmsplus.mobile.feature.tasks.resources.tasks_empty_all_message
import com.edmsplus.mobile.feature.tasks.resources.tasks_empty_all_title
import com.edmsplus.mobile.feature.tasks.resources.tasks_empty_completed_message
import com.edmsplus.mobile.feature.tasks.resources.tasks_empty_completed_title
import com.edmsplus.mobile.feature.tasks.resources.tasks_empty_search_message
import com.edmsplus.mobile.feature.tasks.resources.tasks_empty_search_title
import com.edmsplus.mobile.feature.tasks.resources.tasks_empty_today_message
import com.edmsplus.mobile.feature.tasks.resources.tasks_empty_today_title
import com.edmsplus.mobile.feature.tasks.resources.tasks_empty_upcoming_message
import com.edmsplus.mobile.feature.tasks.resources.tasks_empty_upcoming_title
import com.edmsplus.mobile.feature.tasks.resources.tasks_group_completed
import com.edmsplus.mobile.feature.tasks.resources.tasks_group_no_date
import com.edmsplus.mobile.feature.tasks.resources.tasks_group_overdue
import com.edmsplus.mobile.feature.tasks.resources.tasks_group_today
import com.edmsplus.mobile.feature.tasks.resources.tasks_group_tomorrow
import com.edmsplus.mobile.feature.tasks.resources.tasks_new
import com.edmsplus.mobile.feature.tasks.resources.tasks_search_hint
import com.edmsplus.mobile.feature.tasks.resources.tasks_show_list
import com.edmsplus.mobile.feature.tasks.resources.tasks_show_month
import com.edmsplus.mobile.feature.tasks.resources.tasks_summary_both
import com.edmsplus.mobile.feature.tasks.resources.tasks_summary_clear
import com.edmsplus.mobile.feature.tasks.resources.tasks_summary_due
import com.edmsplus.mobile.feature.tasks.resources.tasks_summary_overdue
import com.edmsplus.mobile.feature.tasks.resources.tasks_view_all
import com.edmsplus.mobile.feature.tasks.resources.tasks_view_completed
import com.edmsplus.mobile.feature.tasks.resources.tasks_view_options
import com.edmsplus.mobile.feature.tasks.resources.tasks_view_options_active
import com.edmsplus.mobile.feature.tasks.resources.tasks_view_today
import com.edmsplus.mobile.feature.tasks.resources.tasks_view_upcoming
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun TasksScreen(
    state: TasksUiState,
    onAction: (TasksAction) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    zone: TimeZone = TimeZoneContext.System.currentTimeZone(),
) {
    val listState = rememberLazyListState()
    ScrollToTopOnChange(listState, "${state.shownQuery}|${state.grouping}")
    EdmsScaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
        floatingActionButton = {
            EdmsFab(stringResource(Res.string.tasks_new), EdmsIcons.Plus, onClick = { onAction(TasksAction.NewTask) })
        },
    ) { padding ->
        val body = Modifier.padding(padding).fillMaxSize()
        // The toolbar is the first item of the list in every layout, so rotating keeps its focus and text.
        val toolbar: @Composable () -> Unit = { TasksHeader(state, onAction) }
        when (state.mode) {
            TasksMode.List -> TaskListBody(state, onAction, zone, listState, toolbar, body)
            TasksMode.Month -> TaskMonthBody(state, onAction, zone, toolbar, body)
        }
        if (state.showViewSheet) {
            ViewOptionsSheet(
                grouping = state.grouping,
                assignment = state.assignment,
                showGrouping = state.mode == TasksMode.List,
                onGrouping = { onAction(TasksAction.SelectGrouping(it)) },
                onAssignment = { onAction(TasksAction.SelectAssignment(it)) },
                onDismiss = { onAction(TasksAction.SetViewSheet(false)) },
            )
        }
    }
}

@Composable
private fun TasksHeader(state: TasksUiState, onAction: (TasksAction) -> Unit) {
    val inMonth = state.mode == TasksMode.Month
    Column(
        Modifier.fillMaxWidth().background(EdmsTheme.colors.background).padding(bottom = EdmsTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = EdmsTheme.spacing.lg, end = EdmsTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs),
        ) {
            if (inMonth) {
                Spacer(Modifier.weight(1f))
            } else {
                EdmsSearchField(
                    value = state.query,
                    onValueChange = { onAction(TasksAction.ChangeQuery(it)) },
                    modifier = Modifier.weight(1f),
                    placeholder = stringResource(Res.string.tasks_search_hint),
                )
            }
            ViewOptionsButton(state.activeFilterCount) { onAction(TasksAction.SetViewSheet(true)) }
            EdmsIconButton(
                icon = if (inMonth) EdmsIcons.List else EdmsIcons.CalendarDays,
                contentDescription = stringResource(if (inMonth) Res.string.tasks_show_list else Res.string.tasks_show_month),
                onClick = { onAction(TasksAction.SelectMode(if (inMonth) TasksMode.List else TasksMode.Month)) },
            )
        }
        if (!inMonth) {
            val chips = listOf(
                ChipItem(TaskView.TODAY.name, stringResource(Res.string.tasks_view_today)),
                ChipItem(TaskView.UPCOMING.name, stringResource(Res.string.tasks_view_upcoming)),
                ChipItem(TaskView.ALL.name, stringResource(Res.string.tasks_view_all)),
                ChipItem(TaskView.COMPLETED.name, stringResource(Res.string.tasks_view_completed)),
            )
            FilterChipRow(
                items = chips,
                selectedId = state.view.name,
                onSelect = { onAction(TasksAction.SelectView(TaskView.valueOf(it))) },
            )
            Summary(state)
        }
    }
}

@Composable
private fun Summary(state: TasksUiState) {
    val list = (state.tasks as? LoadState.Content)?.value ?: return
    val due = list.summary.dueToday
    val overdue = list.summary.overdue
    val text = when {
        due > 0 && overdue > 0 -> stringResource(Res.string.tasks_summary_both, due, overdue)
        due > 0 -> stringResource(Res.string.tasks_summary_due, due)
        overdue > 0 -> stringResource(Res.string.tasks_summary_overdue, overdue)
        else -> stringResource(Res.string.tasks_summary_clear)
    }
    Text(
        text,
        modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
        style = EdmsTheme.typography.bodyStrong,
        color = if (overdue > 0) EdmsTheme.colors.danger.content else EdmsTheme.colors.textMuted,
    )
}

/** A new query or grouping starts at the top; coming back from a task keeps the position. */
@Composable
private fun ScrollToTopOnChange(listState: LazyListState, key: String) {
    var shown by rememberSaveable { mutableStateOf(key) }
    LaunchedEffect(key) {
        if (shown != key) {
            listState.scrollToItem(0)
            shown = key
        }
    }
}

@Composable
private fun ViewOptionsButton(activeCount: Int, onClick: () -> Unit) {
    val description = if (activeCount > 0) {
        stringResource(Res.string.tasks_view_options_active, activeCount)
    } else {
        stringResource(Res.string.tasks_view_options)
    }
    Box {
        EdmsIconButton(EdmsIcons.ListFilter, contentDescription = description, onClick = onClick)
        CountBadge(activeCount, Modifier.align(Alignment.TopEnd))
    }
}

/**
 * The toolbar as the first list item. It stays pinned while the window is tall; on a short one the empty
 * sticky item after it pushes it off, so it scrolls away. Either way it is the same item.
 */
internal fun LazyListScope.toolbarItem(pinned: Boolean, toolbar: @Composable () -> Unit) {
    stickyHeader(key = "toolbar") { toolbar() }
    if (!pinned) stickyHeader(key = "toolbar-release") { Spacer(Modifier.fillMaxWidth()) }
}

@Composable
private fun TaskListBody(
    state: TasksUiState,
    onAction: (TasksAction) -> Unit,
    zone: TimeZone,
    listState: LazyListState,
    toolbar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pinned = !isCompactHeight()
    val formatter = remember { RelativeDateFormatter() }
    val list = (state.tasks as? LoadState.Content)?.value?.takeIf { it.items.isNotEmpty() }
    val grouping = if (state.view == TaskView.COMPLETED) TaskGrouping.DATE else state.grouping
    val groups = remember(list, grouping, state.now) {
        list?.let { TaskRules.group(it.items, grouping, state.now, zone) }.orEmpty()
    }
    LazyColumn(modifier = modifier, state = listState, contentPadding = PaddingValues(bottom = 96.dp)) {
        toolbarItem(pinned, toolbar)
        if (list == null) {
            item(key = "state") {
                StateHost(
                    state = state.tasks,
                    onRetry = { onAction(TasksAction.Retry) },
                    modifier = Modifier.fillParentMaxHeight(if (pinned) 0.7f else 1f).fillMaxWidth(),
                    emptyWhen = { it.items.isEmpty() },
                    empty = { TasksEmpty(state) },
                ) {}
            }
        }
        groups.forEach { group ->
            item(key = "header-${group.key}") {
                SectionHeader(
                    groupTitle(group.key, state.today),
                    Modifier.padding(horizontal = EdmsTheme.spacing.lg).animateItem(),
                )
            }
            items(group.tasks, key = { it.id.value }) { task ->
                TaskRow(
                    task = task,
                    overdue = TaskRules.isOverdue(task, state.now, zone),
                    me = state.me,
                    showDay = group.key !is GroupKey.Day,
                    formatter = formatter,
                    onToggle = { onAction(if (task.isDone) TasksAction.Undo(task.id) else TasksAction.Complete(task)) },
                    onClick = { onAction(TasksAction.OpenTask(task.id)) },
                    busy = task.id in state.completing,
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
internal fun groupTitle(key: GroupKey, today: LocalDate): String = when (key) {
    GroupKey.Overdue -> stringResource(Res.string.tasks_group_overdue)
    is GroupKey.Day -> when (key.date) {
        today -> stringResource(Res.string.tasks_group_today)
        today.plus(1, DateTimeUnit.DAY) -> stringResource(Res.string.tasks_group_tomorrow)
        else -> DateText.date(key.date)
    }
    GroupKey.NoDate -> stringResource(Res.string.tasks_group_no_date)
    GroupKey.Completed -> stringResource(Res.string.tasks_group_completed)
    is GroupKey.Priority -> key.priority.label()
    is GroupKey.Status -> key.status.label()
}

@Composable
private fun TasksEmpty(state: TasksUiState) {
    if (state.isFiltered) {
        EmptyState(
            title = stringResource(Res.string.tasks_empty_search_title),
            message = stringResource(Res.string.tasks_empty_search_message),
            icon = EdmsIcons.Search,
        )
        return
    }
    val (title, message) = when (state.view) {
        TaskView.TODAY -> Res.string.tasks_empty_today_title to Res.string.tasks_empty_today_message
        TaskView.UPCOMING -> Res.string.tasks_empty_upcoming_title to Res.string.tasks_empty_upcoming_message
        TaskView.ALL -> Res.string.tasks_empty_all_title to Res.string.tasks_empty_all_message
        TaskView.COMPLETED -> Res.string.tasks_empty_completed_title to Res.string.tasks_empty_completed_message
    }
    EmptyState(title = stringResource(title), message = stringResource(message), icon = EdmsIcons.ListChecks)
}

@Preview
@Composable
private fun TasksLightPreview() = EdmsTheme(darkTheme = false) {
    TasksScreen(previewTasksState, {}, remember { SnackbarHostState() }, zone = TimeZone.UTC)
}

@Preview
@Composable
private fun TasksDarkPreview() = EdmsTheme(darkTheme = true) {
    TasksScreen(previewTasksState, {}, remember { SnackbarHostState() }, zone = TimeZone.UTC)
}
