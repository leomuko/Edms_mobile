package com.edmsplus.mobile.feature.inbox.memos.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.PriorityTag
import com.edmsplus.mobile.core.designsystem.components.SwipeToggleRow
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.inbox.common.RowFlags
import com.edmsplus.mobile.feature.inbox.common.UnreadDot
import com.edmsplus.mobile.feature.inbox.common.isFlagged
import com.edmsplus.mobile.feature.inbox.common.neededAction
import com.edmsplus.mobile.feature.inbox.common.toLevel
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_mark_read
import com.edmsplus.mobile.feature.inbox.resources.inbox_mark_unread
import com.edmsplus.mobile.feature.inbox.resources.inbox_read_progress
import com.edmsplus.mobile.feature.inbox.resources.inbox_sent_to
import com.edmsplus.mobile.feature.inbox.resources.inbox_sent_to_more
import com.edmsplus.mobile.feature.inbox.resources.inbox_unread_state
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/** One memo in the list. Rows the user received swipe to toggle read; rows the user sent show who has read them. */
@Composable
internal fun MemoRow(
    memo: Memo,
    now: Instant,
    dates: RelativeDateFormatter,
    onClick: () -> Unit,
    onToggleRead: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content = @Composable { MemoRowContent(memo, now, dates, onClick) }
    if (memo.sentByMe) {
        Column(modifier) { content() }
    } else {
        val label = stringResource(if (memo.isUnread) Res.string.inbox_mark_read else Res.string.inbox_mark_unread)
        SwipeToggleRow(
            actionLabel = label,
            actionIcon = if (memo.isUnread) EdmsIcons.MailOpen else EdmsIcons.Mail,
            onToggle = onToggleRead,
            modifier = modifier,
        ) { content() }
    }
}

@Composable
private fun MemoRowContent(memo: Memo, now: Instant, dates: RelativeDateFormatter, onClick: () -> Unit) {
    val colors = EdmsTheme.colors
    val unread = memo.isUnread
    val unreadText = stringResource(Res.string.inbox_unread_state)
    val counterpart = if (memo.sentByMe) null else memo.sender
    val headline = counterpart?.name ?: sentToText(memo)
    val subline = counterpart?.department.orEmpty()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { if (unread) stateDescription = unreadText }
            .padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        Avatar((counterpart ?: memo.to.firstOrNull() ?: memo.sender).toUi(), size = 40.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                Text(
                    text = if (subline.isEmpty()) headline else "$headline · $subline",
                    style = EdmsTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(dates.format(memo.sentAt), style = EdmsTheme.typography.label, color = colors.textMuted, maxLines = 1)
                if (unread) UnreadDot()
            }
            Text(
                memo.subject,
                style = EdmsTheme.typography.body.copy(fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal),
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(memo.preview, style = EdmsTheme.typography.bodySmall, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            RowFlags(
                flagged = if (memo.priority.isFlagged) ({ PriorityTag(memo.priority.toLevel()) }) else null,
                hasAttachments = memo.attachments.isNotEmpty(),
                needed = memo.neededAction(now),
                extra = if (memo.sentByMe) stringResource(Res.string.inbox_read_progress, memo.readCount, memo.recipients.size) else null,
            )
        }
    }
}

@Composable
private fun sentToText(memo: Memo): String {
    val first = memo.to.firstOrNull()?.name.orEmpty()
    val others = memo.to.size - 1
    return if (others > 0) stringResource(Res.string.inbox_sent_to_more, first, others) else stringResource(Res.string.inbox_sent_to, first)
}
