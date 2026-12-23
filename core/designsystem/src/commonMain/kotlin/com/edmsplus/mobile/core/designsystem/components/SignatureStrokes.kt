package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.runtime.Immutable

/** A point on the signature pad as a fraction of its width and height, both in 0..1. */
@Immutable
data class SignaturePoint(val x: Float, val y: Float)

/** One pen-down to pen-up line. Normalised, so it renders the same at any size and survives rotation. */
@Immutable
data class SignatureStroke(val points: List<SignaturePoint>)

/** Turns raw pixel positions into a normalised stroke. Positions outside the pad are clamped to its edge. */
fun normaliseStroke(pixels: List<Pair<Float, Float>>, width: Float, height: Float): SignatureStroke {
    require(width > 0f && height > 0f) { "pad size must be positive" }
    return SignatureStroke(
        pixels.map { (x, y) -> SignaturePoint((x / width).coerceIn(0f, 1f), (y / height).coerceIn(0f, 1f)) },
    )
}

/**
 * Platform-neutral export: one SVG-style path string per stroke ("M x y L x y ..."), scaled to [width] by [height].
 * A single point becomes a zero-length line so a dot is not lost. Empty strokes are skipped.
 */
fun List<SignatureStroke>.toPathData(width: Float, height: Float): List<String> =
    filter { it.points.isNotEmpty() }.map { stroke ->
        val points = if (stroke.points.size == 1) stroke.points + stroke.points else stroke.points
        points.mapIndexed { i, p -> "${if (i == 0) "M" else "L"}${formatCoord(p.x * width)} ${formatCoord(p.y * height)}" }
            .joinToString(" ")
    }

private fun formatCoord(value: Float): String {
    val rounded = (value * 100f).toInt() / 100f
    return if (rounded == rounded.toInt().toFloat()) rounded.toInt().toString() else rounded.toString()
}

/** True when there is something to save. */
fun List<SignatureStroke>.hasInk(): Boolean = any { it.points.isNotEmpty() }
