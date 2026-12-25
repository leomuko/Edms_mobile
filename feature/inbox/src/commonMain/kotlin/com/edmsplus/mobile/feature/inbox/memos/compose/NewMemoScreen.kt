package com.edmsplus.mobile.feature.inbox.memos.compose

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.DataErrorState
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.components.MenuAction
import com.edmsplus.mobile.core.designsystem.components.OverflowMenu
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.aboveKeyboard
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_add_cc
import com.edmsplus.mobile.feature.inbox.resources.inbox_add_recipients
import com.edmsplus.mobile.feature.inbox.resources.inbox_discard_draft
import com.edmsplus.mobile.feature.inbox.resources.inbox_field_cc
import com.edmsplus.mobile.feature.inbox.resources.inbox_field_to
import com.edmsplus.mobile.feature.inbox.resources.inbox_new_memo_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_save_failed
import com.edmsplus.mobile.feature.inbox.resources.inbox_saved
import com.edmsplus.mobile.feature.inbox.resources.inbox_saving
import com.edmsplus.mobile.feature.inbox.resources.inbox_send_memo
import com.edmsplus.mobile.feature.inbox.resources.inbox_sent_done
import com.edmsplus.mobile.feature.inbox.resources.inbox_sent_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_sent_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_sent_view
import com.edmsplus.mobile.feature.inbox.resources.inbox_web_note
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun NewMemoScreen(
    state: NewMemoUiState,
    onAction: (NewMemoAction) -> Unit,
    scrollState: ScrollState,
    fieldOffsets: MutableMap<MemoField, Int>,
    snackbar: SnackbarHostState,
    onViewSent: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    onPickFromDevice: () -> Unit = {},
) {
    val sent = state.sent
    EdmsScaffold(
        modifier = modifier,
        topBar = {
            EdmsTopBar(
                title = stringResource(Res.string.inbox_new_memo_title),
                onBack = if (sent == null) ({ onAction(NewMemoAction.Back) }) else onDone,
                subtitle = if (sent == null) saveStatusText(state.saveStatus) else null,
            ) {
                if (sent == null && !state.restoring && !state.form.isBlank) {
                    OverflowMenu(listOf(MenuAction(stringResource(Res.string.inbox_discard_draft), { onAction(NewMemoAction.AskDiscard) }, EdmsIcons.Trash, destructive = true)))
                }
            }
        },
        bottomBar = {
            if (sent == null && !state.restoring && state.loadError == null) {
                BottomActionBar {
                    EdmsButton(
                        text = stringResource(Res.string.inbox_send_memo),
                        onClick = { onAction(NewMemoAction.Send) },
                        modifier = Modifier.weight(1f),
                        loading = state.busy != Busy.None,
                        enabled = state.uploading == null,
                        leadingIcon = EdmsIcons.Send,
                    )
                }
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbar) },
    ) { padding ->
        val contentModifier = Modifier.aboveKeyboard(padding).fillMaxSize()
        when {
            sent != null -> SentContent(sent, onViewSent = { onViewSent(sent.memo.id.value) }, onDone = onDone, modifier = contentModifier)
            state.loadError != null -> DataErrorState(state.loadError, onRetry = { onAction(NewMemoAction.Retry) }, modifier = contentModifier)
            state.restoring -> ListSkeleton(modifier = contentModifier)
            else -> MemoFormContent(state, onAction, scrollState, fieldOffsets, contentModifier)
        }
    }
    MemoOverlays(state, onAction, onPickFromDevice)
}

@Composable
private fun saveStatusText(status: SaveStatus): String? = when (status) {
    SaveStatus.Idle -> null
    SaveStatus.Saving -> stringResource(Res.string.inbox_saving)
    SaveStatus.Saved -> stringResource(Res.string.inbox_saved)
    SaveStatus.Failed -> stringResource(Res.string.inbox_save_failed)
}

@Composable
private fun MemoFormContent(
    state: NewMemoUiState,
    onAction: (NewMemoAction) -> Unit,
    scrollState: ScrollState,
    fieldOffsets: MutableMap<MemoField, Int>,
    modifier: Modifier,
) {
    val form = state.form
    // Each field reports where it sits, so a failed send can scroll to the first one with an error.
    fun Modifier.tracked(field: MemoField) = onGloballyPositioned { fieldOffsets[field] = it.positionInParent().y.roundToInt() }
    Column(
        modifier = modifier.verticalScroll(scrollState).padding(EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
    ) {
        RecipientField(
            label = stringResource(Res.string.inbox_field_to),
            addLabel = stringResource(Res.string.inbox_add_recipients),
            people = form.to,
            error = state.errors[MemoField.To],
            onAdd = { onAction(NewMemoAction.OpenRecipients(RecipientList.To)) },
            onRemove = { onAction(NewMemoAction.RemoveRecipient(RecipientList.To, it)) },
            modifier = Modifier.tracked(MemoField.To),
            footer = state.recipientCount?.let { recipientTotalText(it) },
        )
        RecipientField(
            label = stringResource(Res.string.inbox_field_cc),
            addLabel = stringResource(Res.string.inbox_add_cc),
            people = form.cc,
            error = null,
            onAdd = { onAction(NewMemoAction.OpenRecipients(RecipientList.Cc)) },
            onRemove = { onAction(NewMemoAction.RemoveRecipient(RecipientList.Cc, it)) },
        )
        SubjectField(form, state.errors[MemoField.Subject], { onAction(NewMemoAction.SubjectChanged(it)) }, Modifier.tracked(MemoField.Subject))
        MessageField(form, state.errors[MemoField.Message], { onAction(NewMemoAction.MessageChanged(it)) }, Modifier.tracked(MemoField.Message))
        AttachmentsField(
            form,
            uploading = state.uploading,
            onAdd = { onAction(NewMemoAction.OpenAttachments) },
            onRemove = { onAction(NewMemoAction.RemoveAttachment(it)) },
        )
        PriorityAndResponse(
            form = form,
            hoursError = state.errors[MemoField.RespondWithin],
            onPriority = { onAction(NewMemoAction.PriorityChanged(it)) },
            onResponse = { onAction(NewMemoAction.RequiredResponseChanged(it)) },
            onHours = { onAction(NewMemoAction.HoursChanged(it)) },
            modifier = Modifier.tracked(MemoField.RespondWithin),
        )
        InfoBanner(text = stringResource(Res.string.inbox_web_note), tone = Tone.Info)
    }
}

@Composable
private fun SentContent(sent: SentMemo, onViewSent: () -> Unit, onDone: () -> Unit, modifier: Modifier) {
    Column(
        modifier = modifier.padding(EdmsTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconTile(EdmsIcons.CircleCheck, tone = Tone.Success, size = 64.dp)
        Text(
            stringResource(Res.string.inbox_sent_title),
            style = EdmsTheme.typography.title,
            color = EdmsTheme.colors.text,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            pluralStringResource(Res.plurals.inbox_sent_message, sent.recipientCount, sent.recipientCount),
            style = EdmsTheme.typography.body,
            color = EdmsTheme.colors.textMuted,
        )
        EdmsButton(stringResource(Res.string.inbox_sent_view), onClick = onViewSent, modifier = Modifier.fillMaxWidth())
        EdmsButton(stringResource(Res.string.inbox_sent_done), onClick = onDone, modifier = Modifier.fillMaxWidth(), style = ButtonStyle.Secondary)
    }
}
