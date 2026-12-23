package com.edmsplus.mobile.feature.workflows.sign

import com.edmsplus.mobile.core.domain.workflows.SignaturePlacement

/**
 * Where the signature sits on one page, as fractions (0..1) of the page width and height, origin top-left.
 * The ink keeps a fixed 3:1 shape and each caption line (name, date) adds a fixed share of the width below it,
 * so only the width is stored and the height follows.
 * ASSUMPTION(api): the placement rectangle holds the ink and the caption the server prints.
 */
data class PlacementBox(val x: Float, val y: Float, val width: Float)

/** Fixed spots for people who cannot drag or resize. */
enum class PlacementPreset { TopLeft, TopRight, Center, BottomLeft, BottomCenter, BottomRight }

object PlacementMath {
    /** Width over height of the signature ink. Matches the signature pad. */
    const val SIGNATURE_ASPECT = 3f
    const val MIN_WIDTH = 0.12f
    const val MAX_WIDTH = 0.6f
    const val DEFAULT_WIDTH = 0.3f
    const val MARGIN = 0.05f
    const val SIZE_STEP = 0.05f
    /** Height of one caption line as a share of the signature's width. */
    const val CAPTION_LINE = 0.1f
    private const val TOLERANCE = 0.0005f

    /**
     * The page shape to pass to the functions below for a signature with [captionLines] lines under the ink: a
     * taller box behaves like the same ink on a proportionally shorter page.
     */
    fun placementAspect(pageAspect: Float, captionLines: Int): Float =
        pageAspect / (1f + SIGNATURE_ASPECT * CAPTION_LINE * captionLines)

    /** [pageAspect] is page height over page width, as `PdfPageSize.aspectRatio` gives it. */
    fun height(width: Float, pageAspect: Float): Float = width / (SIGNATURE_ASPECT * pageAspect)

    /** Widest the signature may be on this page: the height must also fit. */
    fun maxWidth(pageAspect: Float): Float = minOf(MAX_WIDTH, SIGNATURE_ASPECT * pageAspect)

    /** Keeps size within limits and the whole box inside the page. */
    fun clamp(box: PlacementBox, pageAspect: Float): PlacementBox {
        val width = box.width.coerceIn(minOf(MIN_WIDTH, maxWidth(pageAspect)), maxWidth(pageAspect))
        val height = height(width, pageAspect)
        return PlacementBox(
            x = box.x.coerceIn(0f, 1f - width),
            y = box.y.coerceIn(0f, 1f - height),
            width = width,
        )
    }

    /** A tap: the box is centred on the tapped point, then pulled inside the page. */
    fun centredAt(centreX: Float, centreY: Float, width: Float, pageAspect: Float): PlacementBox {
        val w = width.coerceIn(minOf(MIN_WIDTH, maxWidth(pageAspect)), maxWidth(pageAspect))
        return clamp(PlacementBox(centreX - w / 2f, centreY - height(w, pageAspect) / 2f, w), pageAspect)
    }

    fun moved(box: PlacementBox, deltaX: Float, deltaY: Float, pageAspect: Float): PlacementBox =
        clamp(box.copy(x = box.x + deltaX, y = box.y + deltaY), pageAspect)

    /**
     * Grows or shrinks, keeping the top-left corner while there is room. At the right or bottom edge it grows
     * towards the free space instead.
     */
    fun resized(box: PlacementBox, deltaWidth: Float, pageAspect: Float): PlacementBox =
        clamp(box.copy(width = box.width + deltaWidth), pageAspect)

    fun canGrow(box: PlacementBox, pageAspect: Float): Boolean = box.width < maxWidth(pageAspect) - TOLERANCE

    fun canShrink(box: PlacementBox, pageAspect: Float): Boolean =
        box.width > minOf(MIN_WIDTH, maxWidth(pageAspect)) + TOLERANCE

    fun preset(preset: PlacementPreset, width: Float, pageAspect: Float): PlacementBox {
        val w = width.coerceIn(minOf(MIN_WIDTH, maxWidth(pageAspect)), maxWidth(pageAspect))
        val h = height(w, pageAspect)
        val x = when (preset) {
            PlacementPreset.TopLeft, PlacementPreset.BottomLeft -> MARGIN
            PlacementPreset.Center, PlacementPreset.BottomCenter -> (1f - w) / 2f
            PlacementPreset.TopRight, PlacementPreset.BottomRight -> 1f - w - MARGIN
        }
        val y = when (preset) {
            PlacementPreset.TopLeft, PlacementPreset.TopRight -> MARGIN
            PlacementPreset.Center -> (1f - h) / 2f
            PlacementPreset.BottomLeft, PlacementPreset.BottomCenter, PlacementPreset.BottomRight -> 1f - h - MARGIN
        }
        return clamp(PlacementBox(x, y, w), pageAspect)
    }

    /** A drag distance in pixels as a fraction of the page's size in pixels. */
    fun fraction(deltaPx: Float, pagePx: Float): Float = if (pagePx <= 0f) 0f else deltaPx / pagePx

    /** What is sent to the repository. [page] starts at 1. */
    fun toPlacement(page: Int, box: PlacementBox, pageAspect: Float): SignaturePlacement =
        SignaturePlacement(page, box.x, box.y, box.width, height(box.width, pageAspect))
}
