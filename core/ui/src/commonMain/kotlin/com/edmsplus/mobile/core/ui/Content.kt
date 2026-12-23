package com.edmsplus.mobile.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.AttachmentRow
import com.edmsplus.mobile.core.designsystem.components.AttachmentStatus
import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.BodyBlock

/** The body of a memo, letter or circular. Text can be selected and copied. */
@Composable
fun BodyText(blocks: List<BodyBlock>, modifier: Modifier = Modifier) {
    SelectionContainer(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
            blocks.forEach { block ->
                when (block) {
                    is BodyBlock.Paragraph -> BodyLine(block.text)
                    is BodyBlock.Bullets -> Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
                        block.items.forEach { item ->
                            Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                                BodyLine("\u2022")
                                BodyLine(item)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BodyLine(text: String) = Text(text, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)

/** A domain attachment with its size. Open it by navigating to `Preview(attachment.fileId.value)`. */
@Composable
fun AttachmentItem(
    attachment: Attachment,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    status: AttachmentStatus? = null,
) = AttachmentRow(
    name = attachment.name,
    kind = attachment.kind.toUi(),
    modifier = modifier,
    supporting = formatFileSize(attachment.sizeBytes),
    status = status,
    onClick = onClick,
)
