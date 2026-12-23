package com.edmsplus.mobile.feature.documents.preview

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.math.roundToInt

internal const val MIN_ZOOM = 1f
internal const val MAX_ZOOM = 4f
private const val DOUBLE_TAP_ZOOM = 2.5f

/**
 * Where a scroll must be after a zoom by [factor] so the content under [focus] stays there. [leadBefore]
 * and [leadAfter] are the space ahead of the zoomed content, which does not scale with it.
 */
internal fun anchoredScroll(scroll: Float, focus: Float, factor: Float, leadBefore: Float = 0f, leadAfter: Float = 0f): Float =
    ((scroll + focus - leadBefore) * factor + leadAfter - focus).coerceAtLeast(0f)

/** A zoom around [focus] (viewport pixels), from [from] to [to]. */
internal data class ZoomChange(val focus: Offset, val from: Float, val to: Float) {
    val factor: Float get() = to / from
}

/**
 * A scroll position that can only be applied once the zoomed content has been measured: until then the
 * scroll range is still the old one and would clamp it.
 */
internal class PendingScroll(private val scroll: ScrollState) {
    private var target: Float? = null
    private var size = 0

    /** [sizeAfter] is the content's size along this axis once zoomed. */
    fun request(sizeAfter: Int, to: (current: Float) -> Float) {
        target = to(target ?: scroll.value.toFloat())
        size = sizeAfter
    }

    fun onPlaced(placedSize: Int) {
        val to = target ?: return
        if (abs(placedSize - size) > 1) return
        target = null
        scroll.dispatchRawDelta(to - scroll.value)
    }
}

/**
 * A viewport whose content is [viewport width x zoom] wide. Pinch and double tap change the zoom around the
 * point touched; panning is ordinary scrolling (horizontal here, vertical inside [content], which keeps its
 * own position through [onZoom]). Pages are rendered at the zoomed width, so text stays sharp. Single
 * finger drags are never consumed, so the content scrolls as usual.
 */
@Composable
internal fun ZoomView(
    onTap: () -> Unit,
    onZoom: (ZoomChange) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (contentWidth: Dp, viewportWidth: Dp, viewportHeight: Dp) -> Unit,
) {
    var zoom by remember { mutableFloatStateOf(MIN_ZOOM) }
    val scroll = rememberScrollState()
    val horizontal = remember(scroll) { PendingScroll(scroll) }
    val currentTap by rememberUpdatedState(onTap)
    val currentZoom by rememberUpdatedState(onZoom)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val viewportPx by rememberUpdatedState(constraints.maxWidth)
        fun zoomTo(target: Float, focus: Offset) {
            val change = ZoomChange(focus, zoom, target.coerceIn(MIN_ZOOM, MAX_ZOOM))
            if (change.to == change.from) return
            horizontal.request((viewportPx * change.to).roundToInt()) { anchoredScroll(it, focus.x, change.factor) }
            currentZoom(change)
            zoom = change.to
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pinch { factor, centroid -> zoomTo(zoom * factor, centroid) }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { currentTap() },
                        onDoubleTap = { zoomTo(if (zoom > MIN_ZOOM + 0.1f) MIN_ZOOM else DOUBLE_TAP_ZOOM, it) },
                    )
                }
                .horizontalScroll(scroll),
        ) {
            Box(Modifier.onPlaced { horizontal.onPlaced(it.size.width) }) {
                content(this@BoxWithConstraints.maxWidth * zoom, this@BoxWithConstraints.maxWidth, this@BoxWithConstraints.maxHeight)
            }
        }
    }
}

/** Reports pinch factors from two or more fingers and consumes them, so the scroll underneath does not jump. */
private fun Modifier.pinch(onPinch: (factor: Float, centroid: Offset) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.size > 1) {
                val factor = event.calculateZoom()
                if (factor != 1f) onPinch(factor, event.calculateCentroid())
                event.changes.forEach { if (it.positionChanged()) it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}
