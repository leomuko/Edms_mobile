package com.edmsplus.mobile.feature.messages.chat.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsChip
import com.edmsplus.mobile.core.domain.messages.Message
import com.edmsplus.mobile.feature.messages.chat.ChatAction
import com.edmsplus.mobile.feature.messages.chat.canReact
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_reaction_mine
import com.edmsplus.mobile.feature.messages.resources.msg_reaction_other
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ReactionRow(message: Message, onAction: (ChatAction) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
        message.reactions.forEach { reaction ->
            val description = stringResource(
                if (reaction.byMe) Res.string.msg_reaction_mine else Res.string.msg_reaction_other,
                reaction.emoji,
                reaction.by.size,
            )
            EdmsChip(
                label = "${reaction.emoji} ${reaction.by.size}",
                selected = reaction.byMe,
                onClick = { if (message.canReact) onAction(ChatAction.React(message.id, reaction.emoji)) },
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
    }
}
