package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import com.edmsplus.mobile.core.designsystem.EdmsTheme

private const val LabelShare = 0.35f

/** Slightly under [LabelShare], because the gap between the two takes its part of the width. */
private const val LabelFits = 0.33f

/**
 * One fact, such as "Due" and its date. The label sits beside the value, or above it when it would otherwise
 * have to break inside a word (large text, long labels). Screen readers read both together.
 */
@Composable
fun LabelValue(label: String, modifier: Modifier = Modifier, value: @Composable () -> Unit) {
    val style = EdmsTheme.typography.bodySmall
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        val labelWidth = measurer.measure(label, style, softWrap = false, maxLines = 1).size.width
        val labelText: @Composable (Modifier) -> Unit = { Text(label, style = style, color = EdmsTheme.colors.textMuted, modifier = it) }
        if (labelWidth <= constraints.maxWidth * LabelFits) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
                labelText(Modifier.weight(LabelShare))
                Column(Modifier.weight(1f - LabelShare)) { value() }
            }
        } else {
            Column {
                labelText(Modifier)
                value()
            }
        }
    }
}

@Composable
fun LabelValue(label: String, value: String, modifier: Modifier = Modifier) = LabelValue(label, modifier) {
    Text(value, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)
}
