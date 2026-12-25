package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.resources.Res
import com.edmsplus.mobile.core.designsystem.resources.ds_clear
import com.edmsplus.mobile.core.designsystem.resources.ds_signature_description
import com.edmsplus.mobile.core.designsystem.resources.ds_signature_hint
import org.jetbrains.compose.resources.stringResource

object SignaturePadDefaults {
    // A signature is dark ink on paper in both themes, so these do not follow dark mode.
    val Paper = Color.White
    val Ink = Color(0xFF0B1220)

    /** Width over height of the pad. Exports are normalised to this box, so keep it when re-rendering elsewhere. */
    const val AspectRatio = 3f
}


/**
 * Freehand pad. The caller owns [strokes]; each finished line is appended through [onStrokesChange].
 * Shows a "Clear" button once there is ink. Coordinates are normalised (see [SignatureStroke]).
 */
@Composable
fun SignaturePad(
    strokes: List<SignatureStroke>,
    onStrokesChange: (List<SignatureStroke>) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = EdmsTheme.colors
    val current = remember { mutableStateListOf<Offset>() }
    val latestStrokes = rememberUpdatedState(strokes)
    val latestOnChange = rememberUpdatedState(onStrokesChange)
    val description = stringResource(Res.string.ds_signature_description)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(SignaturePadDefaults.AspectRatio)
            .clip(EdmsTheme.shapes.medium)
            .background(SignaturePadDefaults.Paper)
            .border(1.dp, colors.border, EdmsTheme.shapes.medium)
            .semantics { contentDescription = description },
    ) {
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectDragGestures(
                        onDragStart = { start ->
                            current.clear()
                            current.add(start)
                        },
                        onDrag = { change, _ ->
                            current.add(change.position)
                            change.consume()
                        },
                        onDragEnd = {
                            if (current.isNotEmpty()) {
                                val stroke = normaliseStroke(current.map { it.x to it.y }, size.width.toFloat(), size.height.toFloat())
                                latestOnChange.value(latestStrokes.value + stroke)
                            }
                            current.clear()
                        },
                        onDragCancel = { current.clear() },
                    )
                },
        ) {
            val width = 2.5.dp.toPx()
            strokes.forEach { drawSignature(it.points.map { p -> Offset(p.x * size.width, p.y * size.height) }, width) }
            drawSignature(current.toList(), width)
            val baselineY = size.height * 0.78f
            drawLine(Color(0xFFCBD5E1), Offset(size.width * 0.06f, baselineY), Offset(size.width * 0.94f, baselineY), 1.dp.toPx())
        }
        if (strokes.isEmpty() && current.isEmpty()) {
            Text(
                stringResource(Res.string.ds_signature_hint),
                style = EdmsTheme.typography.body,
                color = Color(0xFF64748B),
                modifier = Modifier.align(Alignment.Center),
            )
        } else if (enabled) {
            EdmsButton(
                stringResource(Res.string.ds_clear),
                onClick = { latestOnChange.value(emptyList()) },
                style = ButtonStyle.Text,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
            )
        }
    }
}

/** Draws saved strokes, for previews of a stored signature. Same box ratio as [SignaturePad]. */
@Composable
fun SignatureView(strokes: List<SignatureStroke>, modifier: Modifier = Modifier, ink: Color = SignaturePadDefaults.Ink) {
    Canvas(modifier = modifier.aspectRatio(SignaturePadDefaults.AspectRatio)) {
        val width = 2.5.dp.toPx()
        strokes.forEach { drawSignature(it.points.map { p -> Offset(p.x * size.width, p.y * size.height) }, width, ink) }
    }
}

private fun DrawScope.drawSignature(points: List<Offset>, width: Float, color: Color = SignaturePadDefaults.Ink) {
    if (points.isEmpty()) return
    if (points.size == 1) {
        drawCircle(color, radius = width / 2, center = points.first())
        return
    }
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        // Quadratic curves through the midpoints give a smooth line from sparse touch samples.
        for (i in 1 until points.size - 1) {
            val mid = Offset((points[i].x + points[i + 1].x) / 2, (points[i].y + points[i + 1].y) / 2)
            quadraticTo(points[i].x, points[i].y, mid.x, mid.y)
        }
        lineTo(points.last().x, points.last().y)
    }
    drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
