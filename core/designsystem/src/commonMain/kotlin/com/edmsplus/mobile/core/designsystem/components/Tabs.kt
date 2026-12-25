package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme

@Immutable
data class SegmentedTab(val label: String, val count: Int? = null)

/** Full-width segmented control with optional counts, for "Memos | Letters | Circulars" and "Workflows | Tasks". */
@Composable
fun SegmentedTabs(
    tabs: List<SegmentedTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val labelStyle = tabLabelStyle(tabs, constraints.maxWidth)
        SegmentedTabRow(tabs, selectedIndex, onSelect, labelStyle)
    }
}

/**
 * The label style for every tab, made smaller when the longest label would not fit on one line. At large text
 * sizes three labels do not fit side by side, and breaking "Memos" in two reads worse than a smaller word.
 */
@Composable
private fun tabLabelStyle(tabs: List<SegmentedTab>, width: Int): TextStyle {
    val style = EdmsTheme.typography.button
    val measurer = rememberTextMeasurer()
    return with(LocalDensity.current) {
        val chrome = (TabPadding * 2 + TabGap).toPx()
        val scale = tabs.minOf { tab ->
            val room = width / tabs.size - chrome - if ((tab.count ?: 0) > 0) TabBadgeRoom.toPx() else 0f
            room / measurer.measure(tab.label, style, softWrap = false, maxLines = 1).size.width
        }.coerceIn(MinTabLabelScale, 1f)
        // Scaled in pixels: Android enlarges big text less than small text, so scaling the sp value would not fit.
        if (scale == 1f) style else style.copy(fontSize = (style.fontSize.toPx() * scale).toSp(), lineHeight = (style.lineHeight.toPx() * scale).toSp())
    }
}

private val TabPadding = 6.dp
private val TabGap = 5.dp

/** A two-digit badge and the space before it. */
private val TabBadgeRoom = 36.dp
private const val MinTabLabelScale = 0.5f

@Composable
private fun SegmentedTabRow(tabs: List<SegmentedTab>, selectedIndex: Int, onSelect: (Int) -> Unit, labelStyle: TextStyle) {
    val colors = EdmsTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(EdmsTheme.shapes.medium)
            .background(colors.raised)
            .border(BorderStroke(1.dp, colors.border), EdmsTheme.shapes.medium)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        tabs.forEachIndexed { index, tab ->
            val selected = index == selectedIndex
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 44.dp)
                    .clip(EdmsTheme.shapes.small)
                    .background(if (selected) colors.primary else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) })
                    .padding(horizontal = TabPadding, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tab.label,
                    style = labelStyle,
                    color = if (selected) colors.onPrimary else colors.text,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (tab.count != null && tab.count > 0) {
                    CountBadge(
                        count = tab.count,
                        containerColor = if (selected) colors.onPrimary else colors.primary,
                        contentColor = if (selected) colors.primary else colors.onPrimary,
                    )
                }
            }
        }
    }
}

/** A filter chip. Selected chips are filled; [count] shows after the label. */
@Composable
fun EdmsChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
    leadingIcon: ImageVector? = null,
) {
    val colors = EdmsTheme.colors
    val shape = EdmsTheme.shapes.pill
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 36.dp)
            .clip(shape)
            .background(if (selected) colors.primary else colors.surface)
            .border(BorderStroke(1.dp, if (selected) colors.primary else colors.border), shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val content = if (selected) colors.onPrimary else colors.text
        if (leadingIcon != null) Icon(leadingIcon, null, tint = content, modifier = Modifier.size(16.dp))
        Text(label, style = EdmsTheme.typography.label, color = content, maxLines = 1)
        if (count != null) {
            Text(
                count.toString(),
                style = EdmsTheme.typography.label,
                color = if (selected) colors.onPrimary else colors.textMuted,
            )
        }
    }
}

@Immutable
data class ChipItem(val id: String, val label: String, val count: Int? = null)

/** Horizontally scrolling single-select chips, edge to edge with [contentPadding] for the screen margin. */
@Composable
fun FilterChipRow(
    items: List<ChipItem>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = EdmsTheme.spacing.lg),
) {
    LazyRow(
        modifier = modifier.selectableGroup(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(items, key = { it.id }) { item ->
            EdmsChip(
                label = item.label,
                selected = item.id == selectedId,
                onClick = { onSelect(item.id) },
                count = item.count,
            )
        }
    }
}
