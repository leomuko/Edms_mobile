package com.edmsplus.mobile.feature.documents.preview

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.SkeletonBox
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.platform.PdfDocument
import com.edmsplus.mobile.core.platform.PdfPageResult
import com.edmsplus.mobile.core.platform.PdfPageSize
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_preview_page_description
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/** Rendered widths are rounded up to this, so a pinch re-renders a page once per step instead of on every frame. */
private const val RENDER_STEP_PX = 256
private const val MAX_RENDER_PX = 4096
internal val PAGE_GAP = 12.dp

/**
 * All pages of a PDF in a LazyColumn. Each page's height comes from [PdfDocument.pageSizes], so the list
 * has its final length before anything is rendered. A page renders while it is on screen (or just beside
 * it) and its bitmap is dropped when it scrolls away.
 */
@Composable
internal fun PdfPages(document: PdfDocument, state: LazyListState, pageWidth: Dp, padding: PaddingValues, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.width(pageWidth).fillMaxHeight(),
        state = state,
        contentPadding = padding,
        verticalArrangement = Arrangement.spacedBy(PAGE_GAP),
    ) {
        itemsIndexed(document.pageSizes, key = { index, _ -> index }) { index, size ->
            PdfPage(document, index, size, document.pageCount, Modifier.width(pageWidth))
        }
    }
}

@Composable
private fun PdfPage(document: PdfDocument, index: Int, size: PdfPageSize, pageCount: Int, modifier: Modifier) {
    val density = LocalDensity.current
    var bitmap by remember(document, index) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(document, index) { mutableStateOf(false) }
    val description = stringResource(Res.string.docs_preview_page_description, index + 1, pageCount)

    BoxWithWidth(modifier) { widthDp ->
        val renderPx = with(density) { widthDp.roundToPx() }.let { ((it + RENDER_STEP_PX - 1) / RENDER_STEP_PX * RENDER_STEP_PX).coerceIn(RENDER_STEP_PX, MAX_RENDER_PX) }
        // The previous bitmap stays on screen while a sharper one renders after a zoom.
        LaunchedEffect(document, index, renderPx) {
            when (val result = document.renderPage(index, renderPx)) {
                is PdfPageResult.Rendered -> {
                    bitmap = result.image
                    failed = false
                }
                PdfPageResult.Failed -> failed = bitmap == null
                PdfPageResult.Closed -> Unit
            }
        }
        Box(
            Modifier
                .width(widthDp)
                .aspectRatio(1f / size.aspectRatio)
                .background(Color.White)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            val image = bitmap
            when {
                image != null -> Image(image, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.matchParentSize())
                failed -> Icon(EdmsIcons.CircleAlert, contentDescription = null, tint = EdmsTheme.colors.textMuted)
                else -> SkeletonBox(Modifier.matchParentSize())
            }
        }
    }
}

/** Keeps the point of the page under the fingers where it was; page heights scale with the zoom. */
internal fun LazyListState.keepAnchored(change: ZoomChange) {
    val info = layoutInfo
    val padding = info.beforeContentPadding.toFloat()
    val inList = change.focus.y - padding
    val item = info.visibleItemsInfo.lastOrNull { it.offset <= inList } ?: info.visibleItemsInfo.firstOrNull() ?: return
    // Where the page's top must sit, measured from where the list's content starts.
    val top = change.focus.y - (inList - item.offset) * change.factor - padding
    requestScrollToItem(item.index, -top.roundToInt())
}

/** Gives the content the width it was laid out with, as a [Dp]. */
@Composable
private fun BoxWithWidth(modifier: Modifier, content: @Composable (Dp) -> Unit) {
    BoxWithConstraints(modifier) { content(maxWidth) }
}
