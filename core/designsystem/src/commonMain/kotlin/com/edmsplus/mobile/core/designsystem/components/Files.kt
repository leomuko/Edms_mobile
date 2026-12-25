package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.SemanticColor
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.extensionLength
import com.edmsplus.mobile.core.designsystem.util.middleEllipsize
import com.edmsplus.mobile.core.designsystem.util.stableIndex

/** File categories the design system can tint. Features map their domain `FileKind` to this. */
enum class FileKindUi(val label: String) {
    Pdf("PDF"), Word("DOC"), Excel("XLS"), PowerPoint("PPT"), Image("IMG"), Archive("ZIP"), Text("TXT"), Other("FILE");

    companion object {
        fun fromExtension(extension: String): FileKindUi = when (extension.trim().trimStart('.').lowercase()) {
            "pdf" -> Pdf
            "doc", "docx", "odt", "rtf" -> Word
            "xls", "xlsx", "csv", "ods" -> Excel
            "ppt", "pptx", "odp" -> PowerPoint
            "png", "jpg", "jpeg", "gif", "webp", "heic", "bmp", "svg" -> Image
            "zip", "rar", "7z", "tar", "gz" -> Archive
            "txt", "md", "log" -> Text
            else -> Other
        }
    }
}

@Composable
private fun FileKindUi.tint(): SemanticColor {
    val c = EdmsTheme.colors
    return when (this) {
        FileKindUi.Pdf -> c.danger
        FileKindUi.Word -> c.info
        FileKindUi.Excel -> c.success
        FileKindUi.PowerPoint -> c.orange
        FileKindUi.Image -> c.violet
        FileKindUi.Archive -> c.warning
        FileKindUi.Text -> c.teal
        FileKindUi.Other -> c.neutral
    }
}

/** A tinted page tile with the kind label ("PDF"). Decorative: the file name next to it is what screen readers read. */
@Composable
fun FileIcon(kind: FileKindUi, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val tint = kind.tint()
    val fontSize = with(LocalDensity.current) { (size * 0.26f).toSp() }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.22f))
            .background(tint.container)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val fold = this.size.width * 0.3f
            val corner = Path().apply {
                moveTo(this@Canvas.size.width - fold, 0f)
                lineTo(this@Canvas.size.width, fold)
                lineTo(this@Canvas.size.width, 0f)
                close()
            }
            drawPath(corner, tint.content.copy(alpha = 0.18f))
        }
        Text(
            kind.label,
            style = EdmsTheme.typography.label.copy(fontSize = fontSize, lineHeight = fontSize),
            color = tint.content,
            maxLines = 1,
        )
    }
}

@Immutable
private class FolderGradient(val start: Color, val end: Color)

// White icons sit on these, so every colour keeps at least 3:1 against white.
private val folderGradients = listOf(
    FolderGradient(Color(0xFF3B82F6), Color(0xFF1D4ED8)),
    FolderGradient(Color(0xFF059669), Color(0xFF047857)),
    FolderGradient(Color(0xFF8B5CF6), Color(0xFF6D28D9)),
    FolderGradient(Color(0xFFEF4444), Color(0xFFB91C1C)),
    FolderGradient(Color(0xFFD97706), Color(0xFF92400E)),
    FolderGradient(Color(0xFF0891B2), Color(0xFF155E75)),
    FolderGradient(Color(0xFFDB2777), Color(0xFF9D174D)),
    FolderGradient(Color(0xFF6366F1), Color(0xFF4338CA)),
)

/** Index into the gradient palette for a folder id. Stable across runs and platforms. */
internal fun folderGradientIndex(folderId: String): Int = stableIndex(folderId, folderGradients.size)

/** The gradient square on its own, for list rows. The only place gradients are used. */
@Composable
fun FolderIcon(folderId: String, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val gradient = folderGradients[folderGradientIndex(folderId)]
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(Brush.linearGradient(listOf(gradient.start, gradient.end), Offset.Zero, Offset(size.value * 3, size.value * 3)))
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Icon(EdmsIcons.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
    }
}

/** Grid folder: gradient tile with the name under it. */
@Composable
fun FolderTile(
    folderId: String,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileSize: Dp = 56.dp,
) {
    Column(
        modifier = modifier
            .width(tileSize + 24.dp)
            .clip(EdmsTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FolderIcon(folderId, size = tileSize)
        Text(
            name,
            style = EdmsTheme.typography.label,
            color = EdmsTheme.colors.text,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One line of text that shortens in the middle, so "Quarterly-budget-final-v3.xlsx" keeps its ending. */
@Composable
fun MiddleEllipsisText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = EdmsTheme.typography.body,
    color: Color = EdmsTheme.colors.text,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier) {
        val maxWidth = constraints.maxWidth
        val shown = remember(text, style, maxWidth, density) {
            if (constraints.hasBoundedWidth) fit(text, maxWidth) { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width }
            else text
        }
        Text(
            shown,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.semantics { contentDescription = text },
        )
    }
}

private fun fit(text: String, maxWidth: Int, widthOf: (String) -> Int): String {
    if (widthOf(text) <= maxWidth) return text
    val minTail = extensionLength(text) + 2
    var low = 2
    var high = text.length
    var best = middleEllipsize(text, low, minTail)
    while (low <= high) {
        val mid = (low + high) / 2
        val candidate = middleEllipsize(text, mid, minTail)
        if (widthOf(candidate) <= maxWidth) {
            best = candidate
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return best
}

/** A file in a list: icon tile, name (middle ellipsis), a meta line such as "12 Dec · 340 KB · Amara". */
@Composable
fun FileRow(
    name: String,
    kind: FileKindUi,
    meta: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FileIcon(kind)
        Column(modifier = Modifier.weight(1f)) {
            MiddleEllipsisText(name, Modifier.fillMaxWidth(), EdmsTheme.typography.bodyStrong.copy(fontWeight = FontWeight.Medium))
            Text(meta, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

/** A file card for grid layouts: big icon on top, name, meta. */
@Composable
fun FileCard(
    name: String,
    kind: FileKindUi,
    meta: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EdmsCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(12.dp)) {
        FileIcon(kind, size = 56.dp)
        Box(Modifier.size(8.dp))
        MiddleEllipsisText(name, Modifier.fillMaxWidth(), EdmsTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium))
        Text(meta, style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Label such as "Signature needed" or "Signed" shown on an attachment. */
@Immutable
data class AttachmentStatus(val label: String, val tone: Tone)

/** An attachment on a workflow, memo or task. Optional status pill and remove button. */
@Composable
fun AttachmentRow(
    name: String,
    kind: FileKindUi,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    status: AttachmentStatus? = null,
    onClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeDescription: String? = null,
) {
    val colors = EdmsTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(EdmsTheme.shapes.medium)
            .background(colors.surface)
            .border(1.dp, colors.border, EdmsTheme.shapes.medium)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = if (onRemove != null) 0.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FileIcon(kind)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MiddleEllipsisText(name, Modifier.fillMaxWidth(), EdmsTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
            if (supporting != null) Text(supporting, style = EdmsTheme.typography.label, color = colors.textMuted, maxLines = 1)
            if (status != null) StatusPill(status.label, tone = status.tone)
        }
        if (onRemove != null && removeDescription != null) {
            EdmsIconButton(EdmsIcons.X, removeDescription, onRemove, tint = colors.textMuted)
        }
    }
}
