package com.edmsplus.mobile.feature.inbox.memos.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsSearchField
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.FileRow
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.components.PersonPicker
import com.edmsplus.mobile.core.designsystem.components.ProgressBar
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.communications.DraftAttachment
import com.edmsplus.mobile.core.ui.formatFileSize
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_attach_from_device
import com.edmsplus.mobile.feature.inbox.resources.inbox_attach_from_device_note
import com.edmsplus.mobile.feature.inbox.resources.inbox_attachments_empty
import com.edmsplus.mobile.feature.inbox.resources.inbox_attachments_empty_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_attachments_recent
import com.edmsplus.mobile.feature.inbox.resources.inbox_attachments_search
import com.edmsplus.mobile.feature.inbox.resources.inbox_attachments_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_discard_confirm
import com.edmsplus.mobile.feature.inbox.resources.inbox_discard_draft
import com.edmsplus.mobile.feature.inbox.resources.inbox_discard_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_discard_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_field_cc
import com.edmsplus.mobile.feature.inbox.resources.inbox_field_to
import com.edmsplus.mobile.feature.inbox.resources.inbox_leave_keep
import com.edmsplus.mobile.feature.inbox.resources.inbox_leave_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_leave_stay
import com.edmsplus.mobile.feature.inbox.resources.inbox_leave_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_picker_cc_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_picker_done
import com.edmsplus.mobile.feature.inbox.resources.inbox_picker_in_other_list
import com.edmsplus.mobile.feature.inbox.resources.inbox_picker_recipients_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_send_confirm
import com.edmsplus.mobile.feature.inbox.resources.inbox_send_confirm_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_send_confirm_no_subject
import com.edmsplus.mobile.feature.inbox.resources.inbox_send_confirm_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_sending
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Draws whichever sheet or dialog the state asks for. At most one is open. */
@Composable
internal fun MemoOverlays(state: NewMemoUiState, onAction: (NewMemoAction) -> Unit, onPickFromDevice: () -> Unit) {
    val dismiss = { onAction(NewMemoAction.DismissOverlay) }
    when (val overlay = state.overlay) {
        MemoOverlay.None -> Unit
        is MemoOverlay.Recipients -> RecipientsSheet(overlay.list, state, onAction)
        MemoOverlay.Attachments -> AttachmentsSheet(state.form.attachments, state.uploading == null, onAction, onPickFromDevice)
        MemoOverlay.LeavePrompt -> LeaveSheet(onAction)
        MemoOverlay.DiscardConfirm -> ConfirmDialog(
            title = stringResource(Res.string.inbox_discard_title),
            message = stringResource(Res.string.inbox_discard_message),
            confirmLabel = stringResource(Res.string.inbox_discard_confirm),
            onConfirm = { onAction(NewMemoAction.ConfirmDiscard) },
            onDismiss = dismiss,
            destructive = true,
        )
        is MemoOverlay.SendConfirm -> ConfirmDialog(
            title = pluralStringResource(Res.plurals.inbox_send_confirm_title, overlay.recipientCount, overlay.recipientCount),
            message = state.form.subject.trim().takeIf { it.isNotEmpty() }
                ?.let { stringResource(Res.string.inbox_send_confirm_message, it) }
                ?: stringResource(Res.string.inbox_send_confirm_no_subject),
            confirmLabel = stringResource(Res.string.inbox_send_confirm),
            onConfirm = { onAction(NewMemoAction.ConfirmSend) },
            onDismiss = dismiss,
        )
    }
    if (state.busy == Busy.Sending) SendingDialog()
}

@Composable
private fun RecipientsSheet(list: RecipientList, state: NewMemoUiState, onAction: (NewMemoAction) -> Unit) {
    val other = if (list == RecipientList.To) state.form.cc else state.form.to
    val mine = if (list == RecipientList.To) state.form.to else state.form.cc
    val otherName = stringResource(if (list == RecipientList.To) Res.string.inbox_field_cc else Res.string.inbox_field_to)
    EdmsBottomSheet(
        onDismiss = { onAction(NewMemoAction.DismissOverlay) },
        title = stringResource(if (list == RecipientList.To) Res.string.inbox_picker_recipients_title else Res.string.inbox_picker_cc_title),
        icon = EdmsIcons.Users,
        scrollable = false,
    ) {
        StateHost(
            state = state.directory,
            onRetry = { onAction(NewMemoAction.RetryDirectory) },
            modifier = Modifier.fillMaxWidth().fillMaxHeight(PICKER_HEIGHT),
        ) { directory ->
            Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
                PersonPicker(
                    people = directory.people.map { it.toUi(subtitle = "${it.jobTitle}, ${it.department}") },
                    selectedIds = mine.map { it.userNo.value.toString() }.toSet(),
                    onSelectionChange = { onAction(NewMemoAction.RecipientsPicked(list, it)) },
                    groups = directory.groups,
                    disabledIds = other.map { it.userNo.value.toString() }.toSet(),
                    disabledReason = stringResource(Res.string.inbox_picker_in_other_list, otherName),
                    modifier = Modifier.weight(1f),
                )
                EdmsButton(
                    stringResource(Res.string.inbox_picker_done),
                    onClick = { onAction(NewMemoAction.DismissOverlay) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private const val PICKER_HEIGHT = 0.8f

@Composable
private fun AttachmentsSheet(
    attached: List<DraftAttachment>,
    canUpload: Boolean,
    onAction: (NewMemoAction) -> Unit,
    onPickFromDevice: () -> Unit,
) {
    val viewModel = koinViewModel<AttachmentPickerViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    EdmsBottomSheet(
        onDismiss = { onAction(NewMemoAction.DismissOverlay) },
        title = stringResource(Res.string.inbox_attachments_title),
        subtitle = if (state.query.isBlank()) stringResource(Res.string.inbox_attachments_recent) else null,
        icon = EdmsIcons.Paperclip,
        scrollable = false,
    ) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(PICKER_HEIGHT), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
            EdmsButton(
                stringResource(Res.string.inbox_attach_from_device),
                onClick = onPickFromDevice,
                modifier = Modifier.fillMaxWidth(),
                style = ButtonStyle.Secondary,
                enabled = canUpload,
                leadingIcon = EdmsIcons.Upload,
            )
            Text(
                stringResource(Res.string.inbox_attach_from_device_note),
                style = EdmsTheme.typography.bodySmall,
                color = EdmsTheme.colors.textMuted,
            )
            EdmsSearchField(
                value = state.query,
                onValueChange = viewModel::onQueryChanged,
                placeholder = stringResource(Res.string.inbox_attachments_search),
            )
            StateHost(
                state = state.files,
                onRetry = viewModel::retry,
                modifier = Modifier.weight(1f),
                skeleton = { ListSkeleton() },
                emptyWhen = { it.isEmpty() },
                empty = {
                    EmptyState(
                        title = stringResource(Res.string.inbox_attachments_empty),
                        message = stringResource(Res.string.inbox_attachments_empty_message),
                        icon = EdmsIcons.Search,
                    )
                },
            ) { files ->
                LazyColumn {
                    items(files, key = { it.id.value }) { file ->
                        val added = attached.any { it.fileId == file.id }
                        FileRow(
                            name = file.name,
                            kind = file.kind.toUi(),
                            meta = formatFileSize(file.sizeBytes),
                            onClick = if (added) null else ({ onAction(NewMemoAction.AttachmentPicked(DraftAttachment(file.id, file.name, file.sizeBytes))) }),
                            trailing = if (added) ({ Icon(EdmsIcons.Check, contentDescription = null, tint = EdmsTheme.colors.success.content) }) else null,
                        )
                    }
                }
            }
            EdmsButton(
                stringResource(Res.string.inbox_picker_done),
                onClick = { onAction(NewMemoAction.DismissOverlay) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun LeaveSheet(onAction: (NewMemoAction) -> Unit) {
    EdmsBottomSheet(
        onDismiss = { onAction(NewMemoAction.DismissOverlay) },
        title = stringResource(Res.string.inbox_leave_title),
        icon = EdmsIcons.FilePen,
    ) {
        Text(stringResource(Res.string.inbox_leave_message), style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted)
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm), modifier = Modifier.padding(top = EdmsTheme.spacing.md)) {
            EdmsButton(
                stringResource(Res.string.inbox_leave_keep),
                onClick = { onAction(NewMemoAction.KeepDraftAndLeave) },
                modifier = Modifier.fillMaxWidth(),
            )
            EdmsButton(
                stringResource(Res.string.inbox_discard_draft),
                onClick = { onAction(NewMemoAction.AskDiscard) },
                modifier = Modifier.fillMaxWidth(),
                style = ButtonStyle.Danger,
                leadingIcon = EdmsIcons.Trash,
            )
            EdmsButton(
                stringResource(Res.string.inbox_leave_stay),
                onClick = { onAction(NewMemoAction.DismissOverlay) },
                modifier = Modifier.fillMaxWidth(),
                style = ButtonStyle.Text,
            )
        }
    }
}

/** Blocks the screen while the memo goes out, so nothing can change under it and it cannot be sent twice. */
@Composable
private fun SendingDialog() {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        EdmsCard {
            Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(Res.string.inbox_sending), style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text)
                ProgressBar(progress = null, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
