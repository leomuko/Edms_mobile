package com.edmsplus.mobile.feature.inbox.memos.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.PersonRow
import com.edmsplus.mobile.core.designsystem.components.PriorityTag
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.Comment
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.ui.BodyText
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.inbox.common.AttachmentsSection
import com.edmsplus.mobile.feature.inbox.common.HeaderField
import com.edmsplus.mobile.feature.inbox.common.HeaderText
import com.edmsplus.mobile.feature.inbox.common.StatusLine
import com.edmsplus.mobile.feature.inbox.common.toLevel
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_cc
import com.edmsplus.mobile.feature.inbox.resources.inbox_comment_hint
import com.edmsplus.mobile.feature.inbox.resources.inbox_comment_send
import com.edmsplus.mobile.feature.inbox.resources.inbox_date
import com.edmsplus.mobile.feature.inbox.resources.inbox_discussion
import com.edmsplus.mobile.feature.inbox.resources.inbox_from
import com.edmsplus.mobile.feature.inbox.resources.inbox_no_comments
import com.edmsplus.mobile.feature.inbox.resources.inbox_reference
import com.edmsplus.mobile.feature.inbox.resources.inbox_required_acknowledge
import com.edmsplus.mobile.feature.inbox.resources.inbox_required_feedback
import com.edmsplus.mobile.feature.inbox.resources.inbox_show_all_recipients
import com.edmsplus.mobile.feature.inbox.resources.inbox_show_fewer_recipients
import com.edmsplus.mobile.feature.inbox.resources.inbox_status
import com.edmsplus.mobile.feature.inbox.resources.inbox_status_acknowledged
import com.edmsplus.mobile.feature.inbox.resources.inbox_status_due
import com.edmsplus.mobile.feature.inbox.resources.inbox_status_overdue
import com.edmsplus.mobile.feature.inbox.resources.inbox_status_read_only
import com.edmsplus.mobile.feature.inbox.resources.inbox_status_responded
import com.edmsplus.mobile.feature.inbox.resources.inbox_status_sent_progress
import com.edmsplus.mobile.feature.inbox.resources.inbox_thru
import com.edmsplus.mobile.feature.inbox.resources.inbox_to
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/** The memo as a document: header block, body, attachments, status and discussion. */
@Composable
internal fun MemoDocument(
    memo: Memo,
    state: MemoDetailUiState,
    dates: RelativeDateFormatter,
    onAction: (MemoDetailAction) -> Unit,
    onOpenAttachment: (Attachment) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg)) {
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            Text(
                memo.subject,
                style = EdmsTheme.typography.heading,
                color = EdmsTheme.colors.text,
                modifier = Modifier.semantics { heading() },
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                PriorityTag(memo.priority.toLevel())
                when (memo.requiredResponse) {
                    RequiredResponse.ACKNOWLEDGE -> StatusPill(stringResource(Res.string.inbox_required_acknowledge), tone = Tone.Info)
                    RequiredResponse.FEEDBACK -> StatusPill(stringResource(Res.string.inbox_required_feedback), tone = Tone.Info)
                    RequiredResponse.READ -> Unit
                }
            }
        }
        MemoHeader(memo, expanded = state.recipientsExpanded, onToggle = { onAction(MemoDetailAction.ToggleRecipients) })
        EdmsDivider()
        BodyText(memo.body)
        AttachmentsSection(memo.attachments, onOpenAttachment)
        MemoStatus(memo, state.now)
        Discussion(memo.comments, state, dates, onAction)
    }
}

@Composable
private fun MemoHeader(memo: Memo, expanded: Boolean, onToggle: () -> Unit) {
    EdmsCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
            HeaderField(stringResource(Res.string.inbox_from)) { PersonLine(memo.sender) }
            HeaderField(stringResource(Res.string.inbox_to)) { RecipientsLine(memo.to, expanded, onToggle) }
            if (memo.cc.isNotEmpty()) {
                HeaderField(stringResource(Res.string.inbox_cc)) { HeaderText(memo.cc.joinToString { it.name }) }
            }
            if (memo.thru.isNotEmpty()) {
                HeaderField(stringResource(Res.string.inbox_thru)) { HeaderText(memo.thru.joinToString { it.name }) }
            }
            HeaderField(stringResource(Res.string.inbox_date)) { HeaderText(DateText.dateTime(memo.sentAt)) }
            HeaderField(stringResource(Res.string.inbox_reference)) { HeaderText(memo.reference) }
        }
    }
}

@Composable
private fun PersonLine(person: Person) {
    Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Avatar(person.toUi(), size = 28.dp)
        Column {
            Text(person.name, style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text)
            Text("${person.jobTitle}, ${person.department}", style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
        }
    }
}

/** A few names inline; "Show all 12" opens the full list. */
@Composable
private fun RecipientsLine(people: List<Person>, expanded: Boolean, onToggle: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
        if (expanded || people.size <= INLINE_RECIPIENTS) {
            people.forEach { PersonRow(it.toUi(subtitle = it.department), modifier = Modifier.padding(0.dp)) }
        } else {
            HeaderText(people.take(INLINE_RECIPIENTS).joinToString { it.name })
        }
        if (people.size > INLINE_RECIPIENTS) {
            EdmsButton(
                text = if (expanded) {
                    stringResource(Res.string.inbox_show_fewer_recipients)
                } else {
                    stringResource(Res.string.inbox_show_all_recipients, people.size)
                },
                onClick = onToggle,
                style = ButtonStyle.Text,
            )
        }
    }
}

private const val INLINE_RECIPIENTS = 3

@Composable
private fun MemoStatus(memo: Memo, now: Instant) {
    val due = memo.responseDueAt
    val acknowledgedAt = memo.acknowledgedAt
    val response = memo.response
    val readAt = memo.readAt
    Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
        SectionHeader(stringResource(Res.string.inbox_status))
        when {
            memo.sentByMe -> StatusLine(
                stringResource(Res.string.inbox_status_sent_progress, memo.readCount, memo.recipients.size, memo.recipients.count { it.acknowledgedAt != null }),
                Tone.Info,
                EdmsIcons.Eye,
            )
            acknowledgedAt != null -> StatusLine(
                stringResource(Res.string.inbox_status_acknowledged, DateText.dateTime(acknowledgedAt)),
                Tone.Success,
                EdmsIcons.CircleCheck,
            )
            response != null -> {
                StatusLine(stringResource(Res.string.inbox_status_responded, DateText.dateTime(response.at)), Tone.Success, EdmsIcons.CircleCheck)
                EdmsCard(modifier = Modifier.fillMaxWidth()) { HeaderText(response.text) }
            }
            due != null && due < now -> StatusLine(stringResource(Res.string.inbox_status_overdue, DateText.dateTime(due)), Tone.Danger, EdmsIcons.Clock)
            due != null -> StatusLine(stringResource(Res.string.inbox_status_due, DateText.dateTime(due)), Tone.Warning, EdmsIcons.Clock)
            readAt != null -> StatusLine(stringResource(Res.string.inbox_status_read_only, DateText.dateTime(readAt)), Tone.Neutral, EdmsIcons.Eye)
        }
    }
}

@Composable
private fun Discussion(
    comments: List<Comment>,
    state: MemoDetailUiState,
    dates: RelativeDateFormatter,
    onAction: (MemoDetailAction) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
        SectionHeader(stringResource(Res.string.inbox_discussion))
        if (comments.isEmpty()) {
            Text(stringResource(Res.string.inbox_no_comments), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
        }
        comments.forEach { comment ->
            Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
                Avatar(comment.author.toUi(), size = 32.dp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                        Text(comment.author.name, style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text)
                        Text(dates.format(comment.at), style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
                    }
                    Text(comment.text, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)
                }
            }
        }
        EdmsTextField(
            value = state.comment,
            onValueChange = { onAction(MemoDetailAction.CommentChanged(it)) },
            placeholder = stringResource(Res.string.inbox_comment_hint),
            singleLine = false,
            maxLines = 4,
            enabled = state.pending != MemoPending.Commenting,
            trailing = {
                EdmsIconButton(
                    icon = EdmsIcons.Send,
                    contentDescription = stringResource(Res.string.inbox_comment_send),
                    onClick = { onAction(MemoDetailAction.SendComment) },
                    enabled = state.canSendComment,
                    modifier = Modifier.size(48.dp),
                )
            },
        )
    }
}
