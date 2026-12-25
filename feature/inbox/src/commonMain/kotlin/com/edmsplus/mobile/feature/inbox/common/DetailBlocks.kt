package com.edmsplus.mobile.feature.inbox.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.isLargeText
import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.ui.AttachmentItem
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_attachments
import org.jetbrains.compose.resources.stringResource

/** A labelled line of the memo header: "From", "Date", "Reference". With large text the label goes above, so it never breaks mid-word. */
@Composable
internal fun HeaderField(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (isLargeText()) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
            Text(label, style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
            content()
        }
        return
    }
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
        Text(
            label,
            style = EdmsTheme.typography.label,
            color = EdmsTheme.colors.textMuted,
            modifier = Modifier.width(HeaderLabelWidth),
        )
        Column(modifier = Modifier.weight(1f)) { content() }
    }
}

private val HeaderLabelWidth = 72.dp

@Composable
internal fun HeaderText(text: String) = Text(text, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)

@Composable
internal fun AttachmentsSection(attachments: List<Attachment>, onOpen: (Attachment) -> Unit, modifier: Modifier = Modifier) {
    if (attachments.isEmpty()) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
        SectionHeader(stringResource(Res.string.inbox_attachments))
        attachments.forEach { attachment ->
            AttachmentItem(attachment, onClick = { onOpen(attachment) })
        }
    }
}

/** A highlighted line about where the item stands: due, done, overdue. */
@Composable
internal fun StatusLine(text: String, tone: Tone, icon: ImageVector = EdmsIcons.Info, modifier: Modifier = Modifier) {
    EdmsCard(modifier = modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md), verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tone = tone)
            Text(text, style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text, modifier = Modifier.weight(1f))
        }
    }
}
