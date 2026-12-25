package com.edmsplus.mobile.feature.tasks.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.LabelValue
import com.edmsplus.mobile.core.designsystem.components.MenuAction
import com.edmsplus.mobile.core.designsystem.components.OverflowMenu
import com.edmsplus.mobile.core.designsystem.components.PersonUi
import com.edmsplus.mobile.core.designsystem.components.PriorityTag
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.aboveKeyboard
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.domain.tasks.TaskStatus
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.tasks.label
import com.edmsplus.mobile.feature.tasks.previewPerson
import com.edmsplus.mobile.feature.tasks.previewTask
import com.edmsplus.mobile.feature.tasks.resources.Res
import com.edmsplus.mobile.feature.tasks.resources.tasks_all_day
import com.edmsplus.mobile.feature.tasks.resources.tasks_assignees
import com.edmsplus.mobile.feature.tasks.resources.tasks_comment_hint
import com.edmsplus.mobile.feature.tasks.resources.tasks_comment_send
import com.edmsplus.mobile.feature.tasks.resources.tasks_comments
import com.edmsplus.mobile.feature.tasks.resources.tasks_complete
import com.edmsplus.mobile.feature.tasks.resources.tasks_copy_title
import com.edmsplus.mobile.feature.tasks.resources.tasks_created_by
import com.edmsplus.mobile.feature.tasks.resources.tasks_delete
import com.edmsplus.mobile.feature.tasks.resources.tasks_delete_confirm
import com.edmsplus.mobile.feature.tasks.resources.tasks_delete_message
import com.edmsplus.mobile.feature.tasks.resources.tasks_detail_title
import com.edmsplus.mobile.feature.tasks.resources.tasks_due
import com.edmsplus.mobile.feature.tasks.resources.tasks_duplicate
import com.edmsplus.mobile.feature.tasks.resources.tasks_edit
import com.edmsplus.mobile.feature.tasks.resources.tasks_linked_item
import com.edmsplus.mobile.feature.tasks.resources.tasks_no_comments
import com.edmsplus.mobile.feature.tasks.resources.tasks_no_description
import com.edmsplus.mobile.feature.tasks.resources.tasks_priority
import com.edmsplus.mobile.feature.tasks.resources.tasks_reopen
import com.edmsplus.mobile.feature.tasks.resources.tasks_start
import com.edmsplus.mobile.feature.tasks.tone
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun TaskDetailScreen(
    state: TaskDetailUiState,
    onAction: (TaskDetailAction) -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val task = (state.task as? LoadState.Content)?.value
    val copyTitle = task?.let { stringResource(Res.string.tasks_copy_title, it.title) }.orEmpty()
    EdmsScaffold(
        modifier = modifier,
        topBar = {
            EdmsTopBar(
                title = stringResource(Res.string.tasks_detail_title),
                onBack = onBack,
                actions = {
                    if (task != null) {
                        OverflowMenu(
                            listOf(
                                MenuAction(stringResource(Res.string.tasks_edit), { onAction(TaskDetailAction.Edit) }, EdmsIcons.Pencil),
                                MenuAction(stringResource(Res.string.tasks_duplicate), { onAction(TaskDetailAction.Duplicate(copyTitle)) }, EdmsIcons.Copy),
                                MenuAction(stringResource(Res.string.tasks_delete), { onAction(TaskDetailAction.AskDelete) }, EdmsIcons.Trash, destructive = true),
                            ),
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (task != null) {
                BottomActionBar {
                    EdmsButton(
                        text = stringResource(if (task.isDone) Res.string.tasks_reopen else Res.string.tasks_complete),
                        onClick = { onAction(TaskDetailAction.ToggleDone) },
                        modifier = Modifier.weight(1f),
                        style = if (task.isDone) ButtonStyle.Secondary else ButtonStyle.Primary,
                        loading = state.busy,
                        leadingIcon = if (task.isDone) EdmsIcons.RotateCcw else EdmsIcons.Check,
                    )
                }
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        StateHost(
            state = state.task,
            onRetry = { onAction(TaskDetailAction.Retry) },
            modifier = Modifier.aboveKeyboard(padding).fillMaxSize(),
            skeleton = { DetailSkeleton() },
        ) { loaded -> TaskDetailContent(loaded, state, onAction) }
    }
    if (state.confirmingDelete && task != null) {
        ConfirmDialog(
            title = stringResource(Res.string.tasks_delete),
            message = stringResource(Res.string.tasks_delete_message, task.title),
            confirmLabel = stringResource(Res.string.tasks_delete_confirm),
            onConfirm = { onAction(TaskDetailAction.ConfirmDelete) },
            onDismiss = { onAction(TaskDetailAction.CancelDelete) },
            destructive = true,
        )
    }
}

@Composable
private fun TaskDetailContent(task: Task, state: TaskDetailUiState, onAction: (TaskDetailAction) -> Unit) {
    val formatter = remember { RelativeDateFormatter() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
    ) {
        Text(
            task.title,
            style = EdmsTheme.typography.heading,
            color = EdmsTheme.colors.text,
            modifier = Modifier.semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            StatusPill(task.status.label(), tone = if (task.status == TaskStatus.DONE) Tone.Success else Tone.Info)
            PriorityTag(task.priority.label(), task.priority.tone())
        }
        EdmsCard {
            LabelValue(stringResource(Res.string.tasks_start), task.startAt?.let { whenText(it, task.allDay) } ?: "\u2014")
            EdmsDivider(Modifier.padding(vertical = EdmsTheme.spacing.sm))
            LabelValue(stringResource(Res.string.tasks_due), task.dueAt?.let { whenText(it, task.allDay) } ?: "\u2014")
            EdmsDivider(Modifier.padding(vertical = EdmsTheme.spacing.sm))
            LabelValue(stringResource(Res.string.tasks_priority), task.priority.label())
        }
        Text(
            task.description.ifBlank { stringResource(Res.string.tasks_no_description) },
            style = EdmsTheme.typography.body,
            color = if (task.description.isBlank()) EdmsTheme.colors.textMuted else EdmsTheme.colors.text,
        )
        SectionHeader(stringResource(Res.string.tasks_assignees))
        task.assignees.forEach { PersonLine(it.name, it.jobTitle, it.toUi()) }
        SectionHeader(stringResource(Res.string.tasks_created_by))
        PersonLine(task.creator.name, task.creator.jobTitle, task.creator.toUi())
        task.linkedItem?.let { linked ->
            SectionHeader(stringResource(Res.string.tasks_linked_item))
            EdmsCard(onClick = { onAction(TaskDetailAction.OpenLinkedItem) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                    Text(
                        linked.title,
                        modifier = Modifier.weight(1f),
                        style = EdmsTheme.typography.bodyStrong,
                        color = EdmsTheme.colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(EdmsIcons.ChevronRight, contentDescription = null, tint = EdmsTheme.colors.textMuted)
                }
            }
        }
        SectionHeader(stringResource(Res.string.tasks_comments))
        if (task.comments.isEmpty()) {
            Text(stringResource(Res.string.tasks_no_comments), style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted)
        }
        task.comments.forEach { comment ->
            Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
                Avatar(comment.author.toUi(), size = 32.dp)
                Column(Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                        Text(comment.author.name, style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text)
                        Text(formatter.format(comment.at), style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
                    }
                    Text(comment.text, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)
                }
            }
        }
        EdmsTextField(
            value = state.comment,
            onValueChange = { onAction(TaskDetailAction.CommentChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(Res.string.tasks_comment_hint),
            singleLine = false,
            maxLines = 4,
            trailing = {
                EdmsIconButton(
                    icon = EdmsIcons.Send,
                    contentDescription = stringResource(Res.string.tasks_comment_send),
                    onClick = { onAction(TaskDetailAction.SendComment) },
                    enabled = state.canSendComment,
                )
            },
        )
    }
}

@Composable
private fun PersonLine(name: String, subtitle: String, person: PersonUi) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
        Avatar(person, size = 36.dp)
        Column {
            Text(name, style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text)
            Text(subtitle, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
        }
    }
}

@Composable
private fun whenText(at: Instant, allDay: Boolean): String =
    if (allDay) "${DateText.date(at)}, ${stringResource(Res.string.tasks_all_day)}" else DateText.dateTime(at)

@Preview
@Composable
private fun TaskDetailLightPreview() = EdmsTheme(darkTheme = false) {
    TaskDetailScreen(TaskDetailUiState(LoadState.Content(previewTask), me = previewPerson.userNo), {}, {}, remember { SnackbarHostState() })
}

@Preview
@Composable
private fun TaskDetailDarkPreview() = EdmsTheme(darkTheme = true) {
    TaskDetailScreen(TaskDetailUiState(LoadState.Content(previewTask), me = previewPerson.userNo), {}, {}, remember { SnackbarHostState() })
}
