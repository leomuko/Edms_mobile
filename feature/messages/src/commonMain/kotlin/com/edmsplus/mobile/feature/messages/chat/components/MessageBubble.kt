package com.edmsplus.mobile.feature.messages.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.messages.Message
import com.edmsplus.mobile.core.domain.messages.MessageQuote
import com.edmsplus.mobile.core.domain.messages.MessageStatus
import com.edmsplus.mobile.core.ui.AttachmentItem
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.messages.chat.ChatAction
import com.edmsplus.mobile.feature.messages.chat.ChatItem
import com.edmsplus.mobile.feature.messages.chat.canDelete
import com.edmsplus.mobile.feature.messages.chat.canEdit
import com.edmsplus.mobile.feature.messages.chat.canReply
import com.edmsplus.mobile.feature.messages.chat.canRetry
import com.edmsplus.mobile.feature.messages.chat.hasActions
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_action_delete
import com.edmsplus.mobile.feature.messages.resources.msg_action_edit
import com.edmsplus.mobile.feature.messages.resources.msg_action_reply
import com.edmsplus.mobile.feature.messages.resources.msg_deleted
import com.edmsplus.mobile.feature.messages.resources.msg_edited
import com.edmsplus.mobile.feature.messages.resources.msg_quote_deleted
import com.edmsplus.mobile.feature.messages.resources.msg_retry
import com.edmsplus.mobile.feature.messages.resources.msg_show_actions
import com.edmsplus.mobile.feature.messages.resources.msg_status_failed
import com.edmsplus.mobile.feature.messages.resources.msg_status_read
import com.edmsplus.mobile.feature.messages.resources.msg_status_sending
import com.edmsplus.mobile.feature.messages.resources.msg_status_sent
import org.jetbrains.compose.resources.stringResource

private val AvatarSlot = 32.dp
private const val BUBBLE_WIDTH_FRACTION = 0.82f

@Composable
internal fun MessageBubble(
    item: ChatItem.Bubble,
    isGroup: Boolean,
    onAction: (ChatAction) -> Unit,
    onOpenFile: (FileId) -> Unit,
) {
    val message = item.message
    val mine = message.fromMe
    val showSender = isGroup && !mine
    Row(
        Modifier.fillMaxWidth().padding(top = if (item.firstInGroup) EdmsTheme.spacing.sm else 2.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (showSender) {
            Box(Modifier.width(AvatarSlot)) {
                if (item.lastInGroup) Avatar(message.sender.toUi(), size = 28.dp)
            }
            Spacer(Modifier.width(EdmsTheme.spacing.xs))
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val limit = maxWidth * BUBBLE_WIDTH_FRACTION
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs),
            ) {
                if (showSender && item.firstInGroup) {
                    Text(message.sender.name, style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
                }
                Bubble(message, Modifier.widthIn(max = limit), onAction, onOpenFile)
                if (message.reactions.isNotEmpty()) ReactionRow(message, onAction, Modifier.widthIn(max = limit))
                // A failed message always says so, wherever it sits in its group.
                if (item.lastInGroup || message.status == MessageStatus.FAILED) Footer(message)
                if (message.canRetry) {
                    EdmsButton(
                        text = stringResource(Res.string.msg_retry),
                        onClick = { onAction(ChatAction.Retry(message.id)) },
                        style = ButtonStyle.Text,
                        leadingIcon = EdmsIcons.RefreshCw,
                    )
                }
            }
        }
    }
}

@Composable
private fun Bubble(
    message: Message,
    modifier: Modifier,
    onAction: (ChatAction) -> Unit,
    onOpenFile: (FileId) -> Unit,
) {
    val colors = EdmsTheme.colors
    val background = if (message.fromMe) colors.primaryContainer else colors.raised
    val foreground = if (message.fromMe) colors.onPrimaryContainer else colors.text
    val open = { onAction(ChatAction.OpenActions(message.id)) }
    val options = stringResource(Res.string.msg_show_actions)
    val accessibilityActions = accessibilityActions(message, onAction)
    val interaction = if (message.hasActions) {
        // Long press for touch; the same actions are listed for screen readers.
        Modifier.combinedClickable(onClickLabel = options, onLongClickLabel = options, onLongClick = open, onClick = open)
            .semantics { customActions = accessibilityActions }
    } else {
        Modifier.semantics(mergeDescendants = true) {}
    }
    Column(
        modifier.clip(EdmsTheme.shapes.tile).background(background).then(interaction)
            .padding(horizontal = EdmsTheme.spacing.md, vertical = EdmsTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs),
    ) {
        if (message.deleted) {
            Text(
                stringResource(Res.string.msg_deleted),
                style = EdmsTheme.typography.body.copy(fontStyle = FontStyle.Italic),
                color = foreground,
            )
            return@Column
        }
        message.replyTo?.let { Quote(it, foreground) }
        if (message.text.isNotEmpty()) Text(message.text, style = EdmsTheme.typography.body, color = foreground)
        message.attachments.forEach { attachment ->
            AttachmentItem(attachment, onClick = { onOpenFile(attachment.fileId) })
        }
    }
}

@Composable
private fun accessibilityActions(message: Message, onAction: (ChatAction) -> Unit): List<CustomAccessibilityAction> {
    val reply = stringResource(Res.string.msg_action_reply)
    val edit = stringResource(Res.string.msg_action_edit)
    val delete = stringResource(Res.string.msg_action_delete)
    fun action(label: String, chosen: ChatAction) = CustomAccessibilityAction(label) {
        onAction(chosen)
        true
    }
    return listOfNotNull(
        action(reply, ChatAction.Reply(message.id)).takeIf { message.canReply },
        action(edit, ChatAction.Edit(message.id)).takeIf { message.canEdit },
        action(delete, ChatAction.RequestDelete(message.id)).takeIf { message.canDelete },
    )
}

@Composable
private fun Quote(quote: MessageQuote, color: androidx.compose.ui.graphics.Color) {
    Column(
        Modifier.clip(EdmsTheme.shapes.small).background(EdmsTheme.colors.surface)
            .padding(horizontal = EdmsTheme.spacing.sm, vertical = EdmsTheme.spacing.xs),
    ) {
        Text(quote.senderName, style = EdmsTheme.typography.label, color = EdmsTheme.colors.text)
        Text(
            quote.text.ifBlank { stringResource(Res.string.msg_quote_deleted) },
            style = EdmsTheme.typography.bodySmall,
            color = EdmsTheme.colors.textMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Time, "Edited" and, for own messages, the delivery state as an icon plus words. */
@Composable
private fun Footer(message: Message) {
    val colors = EdmsTheme.colors
    val failed = message.status == MessageStatus.FAILED
    val tint = if (failed) colors.danger.content else colors.textMuted
    val parts = buildList {
        add(DateText.time(message.sentAt))
        if (message.editedAt != null && !message.deleted) add(stringResource(Res.string.msg_edited))
        if (message.fromMe && !message.deleted) add(stringResource(message.status.labelRes()))
    }
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs),
    ) {
        if (message.fromMe && !message.deleted) {
            val icon = when (message.status) {
                MessageStatus.SENDING -> EdmsIcons.Clock
                MessageStatus.SENT -> EdmsIcons.Check
                MessageStatus.READ -> EdmsIcons.CheckCheck
                MessageStatus.FAILED -> EdmsIcons.CircleAlert
            }
            Icon(icon, contentDescription = null, Modifier.size(14.dp), tint = tint)
        }
        Text(parts.joinToString(" \u00B7 "), style = EdmsTheme.typography.label, color = tint)
    }
}

private fun MessageStatus.labelRes() = when (this) {
    MessageStatus.SENDING -> Res.string.msg_status_sending
    MessageStatus.SENT -> Res.string.msg_status_sent
    MessageStatus.READ -> Res.string.msg_status_read
    MessageStatus.FAILED -> Res.string.msg_status_failed
}
