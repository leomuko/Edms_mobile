package com.edmsplus.mobile.feature.messages.chat.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsChip
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.messages.Message
import com.edmsplus.mobile.feature.messages.chat.ChatAction
import com.edmsplus.mobile.feature.messages.chat.ReactionChoices
import com.edmsplus.mobile.feature.messages.chat.canDelete
import com.edmsplus.mobile.feature.messages.chat.canEdit
import com.edmsplus.mobile.feature.messages.chat.canReact
import com.edmsplus.mobile.feature.messages.chat.canReply
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_action_delete
import com.edmsplus.mobile.feature.messages.resources.msg_action_edit
import com.edmsplus.mobile.feature.messages.resources.msg_action_react
import com.edmsplus.mobile.feature.messages.resources.msg_action_reply
import com.edmsplus.mobile.feature.messages.resources.msg_actions_title
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MessageActionsSheet(message: Message, onAction: (ChatAction) -> Unit) {
    EdmsBottomSheet(
        onDismiss = { onAction(ChatAction.CloseActions) },
        title = stringResource(Res.string.msg_actions_title),
    ) {
        if (message.canReact) Reactions(message, onAction)
        if (message.canReply) {
            ListRow(
                title = stringResource(Res.string.msg_action_reply),
                leading = { Icon(EdmsIcons.Reply, null, tint = EdmsTheme.colors.text) },
                onClick = { onAction(ChatAction.Reply(message.id)) },
            )
        }
        if (message.canEdit) {
            ListRow(
                title = stringResource(Res.string.msg_action_edit),
                leading = { Icon(EdmsIcons.Pencil, null, tint = EdmsTheme.colors.text) },
                onClick = { onAction(ChatAction.Edit(message.id)) },
            )
        }
        if (message.canDelete) {
            ListRow(
                title = stringResource(Res.string.msg_action_delete),
                leading = { Icon(EdmsIcons.Trash, null, tint = EdmsTheme.colors.danger.content) },
                onClick = { onAction(ChatAction.RequestDelete(message.id)) },
            )
        }
    }
}

@Composable
private fun Reactions(message: Message, onAction: (ChatAction) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
        ReactionChoices.forEach { emoji ->
            val description = stringResource(Res.string.msg_action_react, emoji)
            EdmsChip(
                label = emoji,
                selected = message.reactions.any { it.emoji == emoji && it.byMe },
                onClick = { onAction(ChatAction.React(message.id, emoji)) },
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
    }
}
