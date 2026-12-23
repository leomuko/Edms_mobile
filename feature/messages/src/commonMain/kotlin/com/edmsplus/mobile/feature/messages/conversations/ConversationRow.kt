package com.edmsplus.mobile.feature.messages.conversations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.AvatarStack
import com.edmsplus.mobile.core.designsystem.components.CountBadge
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.messages.Conversation
import com.edmsplus.mobile.core.domain.messages.ConversationKind
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_muted
import com.edmsplus.mobile.feature.messages.resources.msg_no_messages_yet
import com.edmsplus.mobile.feature.messages.resources.msg_unread
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val AvatarColumn = 56.dp

@Composable
internal fun ConversationRow(
    conversation: Conversation,
    formatter: RelativeDateFormatter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unread = conversation.unreadCount
    val typography = EdmsTheme.typography
    val colors = EdmsTheme.colors
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(AvatarColumn), contentAlignment = Alignment.Center) { ConversationAvatar(conversation) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
                Text(
                    conversation.title,
                    Modifier.weight(1f, fill = false),
                    style = if (unread > 0) typography.subheading else typography.body,
                    color = colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (conversation.muted) {
                    Icon(EdmsIcons.BellOff, stringResource(Res.string.msg_muted), Modifier.size(14.dp), tint = colors.textMuted)
                }
            }
            Text(
                conversation.lastMessageText?.ifBlank { null } ?: stringResource(Res.string.msg_no_messages_yet),
                style = if (unread > 0) typography.bodyStrong else typography.bodySmall,
                color = if (unread > 0) colors.text else colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
            Text(formatter.format(conversation.lastActivityAt), style = typography.label, color = colors.textMuted)
            if (unread > 0) {
                val description = pluralStringResource(Res.plurals.msg_unread, unread, unread)
                CountBadge(unread, Modifier.semantics { contentDescription = description })
            }
        }
    }
}

@Composable
private fun ConversationAvatar(conversation: Conversation) {
    if (conversation.kind == ConversationKind.GROUP) {
        AvatarStack(conversation.members.map { it.toUi() }, size = 28.dp, max = 2)
    } else {
        // The title of a direct chat is the other person's name.
        val other = conversation.members.firstOrNull { it.name == conversation.title }
        if (other != null) Avatar(other.toUi(), size = 48.dp) else Avatar(conversation.title, size = 48.dp)
    }
}
