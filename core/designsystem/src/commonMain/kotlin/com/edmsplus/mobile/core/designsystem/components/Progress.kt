package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.resources.Res
import com.edmsplus.mobile.core.designsystem.resources.ds_loading
import org.jetbrains.compose.resources.stringResource

/** Thin progress bar. Pass `null` for indeterminate. */
@Composable
fun ProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
    color: Color = EdmsTheme.colors.primary,
) {
    val common = modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
    if (progress == null) {
        LinearProgressIndicator(modifier = common, color = color, trackColor = EdmsTheme.colors.border, strokeCap = StrokeCap.Round)
    } else {
        LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = common, color = color, trackColor = EdmsTheme.colors.border, strokeCap = StrokeCap.Round)
    }
}

/** Circular countdown for sign-in requests and one-time codes. [fraction] is the time remaining, 1 to 0. */
@Composable
fun CountdownRing(
    fraction: Float,
    modifier: Modifier = Modifier,
    size: Dp = 120.dp,
    strokeWidth: Dp = 8.dp,
    color: Color = EdmsTheme.colors.primary,
    content: @Composable () -> Unit = {},
) {
    val track = EdmsTheme.colors.border
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            val inset = strokeWidth.toPx() / 2
            val arcSize = Size(this.size.width - 2 * inset, this.size.height - 2 * inset)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = stroke)
            drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize, style = stroke)
        }
        content()
    }
}

/** Pulsing placeholder block. Reads the animation in the draw phase, so it never recomposes. */
@Composable
fun SkeletonBox(modifier: Modifier = Modifier, shape: Shape = EdmsTheme.shapes.small) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
    val color = EdmsTheme.colors.border
    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind { drawRect(color.copy(alpha = alpha)) },
    )
}

@Composable
private fun SkeletonSemantics(modifier: Modifier, content: @Composable () -> Unit) {
    val description = stringResource(Res.string.ds_loading)
    Box(modifier = modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
        Box(Modifier.clearAndSetSemantics { }) { content() }
    }
}

/** A list row placeholder: round icon, two lines. */
@Composable
fun RowSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBox(Modifier.size(40.dp), EdmsTheme.shapes.medium)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            SkeletonBox(Modifier.fillMaxWidth(0.7f).height(14.dp))
            SkeletonBox(Modifier.fillMaxWidth(0.45f).height(12.dp))
        }
    }
}

@Composable
fun ListSkeleton(modifier: Modifier = Modifier, rows: Int = 6) {
    SkeletonSemantics(modifier) {
        Column {
            repeat(rows) { RowSkeleton() }
        }
    }
}

/** A card placeholder for card lists. */
@Composable
fun CardSkeleton(modifier: Modifier = Modifier) {
    EdmsCard(modifier = modifier.fillMaxWidth()) {
        SkeletonBox(Modifier.fillMaxWidth(0.8f).height(16.dp))
        Box(Modifier.height(10.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.5f).height(12.dp))
        Box(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonBox(Modifier.size(width = 72.dp, height = 22.dp), EdmsTheme.shapes.pill)
            SkeletonBox(Modifier.size(width = 56.dp, height = 22.dp), EdmsTheme.shapes.pill)
        }
    }
}

@Composable
fun CardListSkeleton(modifier: Modifier = Modifier, cards: Int = 4) {
    SkeletonSemantics(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(cards) { CardSkeleton() }
        }
    }
}

/** Placeholder for a detail screen: title, chips, a paragraph. */
@Composable
fun DetailSkeleton(modifier: Modifier = Modifier) {
    SkeletonSemantics(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBox(Modifier.fillMaxWidth(0.85f).height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBox(Modifier.size(width = 80.dp, height = 24.dp), EdmsTheme.shapes.pill)
                SkeletonBox(Modifier.size(width = 64.dp, height = 24.dp), EdmsTheme.shapes.pill)
            }
            Box(Modifier.height(4.dp).background(Color.Transparent))
            repeat(5) { SkeletonBox(Modifier.fillMaxWidth(if (it == 4) 0.6f else 1f).height(14.dp)) }
            Box(Modifier.height(8.dp))
            SkeletonBox(Modifier.fillMaxWidth().height(96.dp), EdmsTheme.shapes.medium)
        }
    }
}
