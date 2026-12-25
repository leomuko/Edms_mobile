package com.edmsplus.mobile.feature.workflows.sign

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.SignaturePadDefaults
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.workflows.SignatureOptions
import com.edmsplus.mobile.core.platform.PdfDocument
import com.edmsplus.mobile.core.platform.PdfPageResult
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.SignatureArtworkView
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_box_description
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_page_description
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_resize_handle
import kotlin.math.roundToInt
import kotlin.time.Clock
import org.jetbrains.compose.resources.stringResource

private const val MAX_RENDER_WIDTH_PX = 1600
private const val CAPTION_TEXT_SHARE = 0.75f

/**
 * One rendered PDF page with the signature on top. A tap places it, a drag moves it, and the corner handle
 * resizes it. Everything reported upwards is a fraction of the page, so the maths needs no pixels.
 */
@Composable
fun PdfPageEditor(
    pdf: PdfDocument,
    page: Int,
    pageAspect: Float,
    box: PlacementBox?,
    artwork: SignatureArtwork,
    options: SignatureOptions,
    signerName: String,
    onPlaceAt: (Float, Float) -> Unit,
    onDrag: (Float, Float) -> Unit,
    onResize: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(Res.string.wf_sign_page_description, page)
    val currentPlace by rememberUpdatedState(onPlaceAt)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val pageWidthPx = with(density) { maxWidth.toPx() }
        val pageHeightPx = pageWidthPx * pageAspect
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f / pageAspect)
                .background(SignaturePadDefaults.Paper)
                .border(1.dp, EdmsTheme.colors.border)
                .semantics { contentDescription = description }
                .pointerInput(page, pageWidthPx) {
                    detectTapGestures { tap -> currentPlace(tap.x / size.width, tap.y / size.height) }
                },
        ) {
            PageBitmap(pdf, page, pageWidthPx.roundToInt())
            if (box != null) {
                SignatureOverlay(box, pageWidthPx, pageHeightPx, pageAspect, artwork, captionOf(options, signerName), onDrag, onResize)
            }
        }
    }
}

@Composable
private fun PageBitmap(pdf: PdfDocument, page: Int, widthPx: Int) {
    val bitmap by produceState<ImageBitmap?>(null, pdf, page, widthPx) {
        value = (pdf.renderPage(page - 1, widthPx.coerceIn(1, MAX_RENDER_WIDTH_PX)) as? PdfPageResult.Rendered)?.image
    }
    bitmap?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillWidth) }
}

@Composable
private fun SignatureOverlay(
    box: PlacementBox,
    pageWidthPx: Float,
    pageHeightPx: Float,
    pageAspect: Float,
    artwork: SignatureArtwork,
    caption: List<String>,
    onDrag: (Float, Float) -> Unit,
    onResize: (Float) -> Unit,
) {
    val density = LocalDensity.current
    val widthPx = box.width * pageWidthPx
    val heightPx = PlacementMath.height(box.width, PlacementMath.placementAspect(pageAspect, caption.size)) * pageHeightPx
    val description = stringResource(Res.string.wf_sign_box_description)
    val resizeDescription = stringResource(Res.string.wf_sign_resize_handle)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentResize by rememberUpdatedState(onResize)
    Box(
        Modifier
            .offset { IntOffset((box.x * pageWidthPx).roundToInt(), (box.y * pageHeightPx).roundToInt()) }
            .size(with(density) { widthPx.toDp() }, with(density) { heightPx.toDp() })
            .border(1.5.dp, EdmsTheme.colors.primary)
            .semantics { contentDescription = description }
            .pointerInput(pageWidthPx, pageHeightPx) {
                detectDragGestures { change, drag ->
                    change.consume()
                    currentDrag(PlacementMath.fraction(drag.x, pageWidthPx), PlacementMath.fraction(drag.y, pageHeightPx))
                }
            },
    ) {
        Column(Modifier.fillMaxSize()) {
            SignatureArtworkView(artwork, Modifier.fillMaxWidth().aspectRatio(PlacementMath.SIGNATURE_ASPECT))
            SignatureCaption(caption, lineHeightPx = widthPx * PlacementMath.CAPTION_LINE)
        }
        // 48 dp touch target around a 20 dp dot on the corner. Unbounded, as a small signature is less than 48 dp tall.
        Box(
            Modifier
                .offset { IntOffset(widthPx.roundToInt() - 24.dp.roundToPx(), heightPx.roundToInt() - 24.dp.roundToPx()) }
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .size(48.dp)
                .semantics { contentDescription = resizeDescription }
                .pointerInput(pageWidthPx) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        currentResize(PlacementMath.fraction(drag.x, pageWidthPx))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(20.dp).clip(CircleShape).background(EdmsTheme.colors.primary)
                    .border(2.dp, EdmsTheme.colors.onPrimary, CircleShape),
            )
        }
    }
}

/** What "include name" and "include date" print under the signature. */
private fun captionOf(options: SignatureOptions, signerName: String): List<String> = buildList {
    if (options.includeName && signerName.isNotBlank()) add(signerName)
    if (options.includeDate) add(DateText.date(Clock.System.now()))
}

/** Sized from the box, not the user's font setting: it is part of the document, so it scales with the signature. */
@Composable
private fun SignatureCaption(lines: List<String>, lineHeightPx: Float) {
    val density = LocalDensity.current
    val style = with(density) {
        EdmsTheme.typography.label.copy(fontSize = (lineHeightPx * CAPTION_TEXT_SHARE).toSp(), lineHeight = lineHeightPx.toSp(), letterSpacing = 0.sp)
    }
    lines.forEach { line ->
        Text(
            line,
            modifier = Modifier.height(with(density) { lineHeightPx.toDp() }),
            style = style,
            color = SignaturePadDefaults.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
