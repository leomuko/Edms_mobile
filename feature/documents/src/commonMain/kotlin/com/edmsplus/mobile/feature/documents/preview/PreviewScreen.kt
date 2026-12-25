package com.edmsplus.mobile.feature.documents.preview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.ErrorState
import com.edmsplus.mobile.core.designsystem.components.MenuAction
import com.edmsplus.mobile.core.designsystem.components.OverflowMenu
import com.edmsplus.mobile.core.designsystem.components.SkeletonBox
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.platform.ImageDecodeResult
import com.edmsplus.mobile.core.platform.ImageDecoder
import com.edmsplus.mobile.core.platform.PdfError
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_download
import com.edmsplus.mobile.feature.documents.resources.docs_preview_external_message
import com.edmsplus.mobile.feature.documents.resources.docs_preview_external_title
import com.edmsplus.mobile.feature.documents.resources.docs_preview_external_title_other
import com.edmsplus.mobile.feature.documents.resources.docs_preview_image_description
import com.edmsplus.mobile.feature.documents.resources.docs_preview_image_failed
import com.edmsplus.mobile.feature.documents.resources.docs_preview_open_in
import com.edmsplus.mobile.feature.documents.resources.docs_preview_page_indicator
import com.edmsplus.mobile.feature.documents.resources.docs_preview_pdf_corrupt
import com.edmsplus.mobile.feature.documents.resources.docs_preview_pdf_password
import com.edmsplus.mobile.feature.documents.resources.docs_preview_pdf_unsupported
import com.edmsplus.mobile.feature.documents.resources.docs_preview_problem_title
import com.edmsplus.mobile.feature.documents.support.label
import kotlin.math.max
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** B5. PDFs and images sit on a dark surround; the top bar hides when the page is tapped. */
@Composable
fun PreviewScreen(state: PreviewUiState, snackbarHost: SnackbarHostState, onBack: () -> Unit, onAction: (PreviewAction) -> Unit) {
    var barVisible by remember { mutableStateOf(true) }
    val loaded = (state.content as? LoadState.Content)?.value
    val dark = loaded is PreviewContent.Pdf || loaded is PreviewContent.Image
    // The bar lies over the content and grows with the font size, so it is measured. It includes the status bar.
    var barHeight by remember { mutableIntStateOf(0) }
    val top = with(LocalDensity.current) { barHeight.toDp() }
    EdmsScaffold(
        containerColor = if (dark) Color.Black else EdmsTheme.colors.background,
        contentWindowInsets = WindowInsets(0),
        contentClearOfSides = false,
        snackbarHost = { EdmsSnackbarHost(snackbarHost) },
    ) { _ ->
        Box(Modifier.fillMaxSize()) {
            val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            StateHost(state.content, onRetry = { onAction(PreviewAction.Retry) }, modifier = Modifier.fillMaxSize().then(sides)) { content ->
                PreviewBody(content, state, top, { barVisible = !barVisible }, onAction)
            }
            AnimatedVisibility(barVisible, Modifier.align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
                EdmsTopBar(title = state.title, modifier = Modifier.onSizeChanged { barHeight = it.height }, onBack = onBack) {
                    OverflowMenu(menu(state, loaded, onAction))
                }
            }
        }
    }
}

@Composable
private fun menu(state: PreviewUiState, loaded: PreviewContent?, onAction: (PreviewAction) -> Unit): List<MenuAction> {
    val openIn = stringResource(Res.string.docs_preview_open_in)
    val download = stringResource(Res.string.docs_download)
    if (loaded == null) return emptyList()
    return buildList {
        add(MenuAction(openIn, { onAction(PreviewAction.OpenInOtherApp) }, EdmsIcons.ExternalLink))
        if (state.canDownload) add(MenuAction(download, { onAction(PreviewAction.Download) }, EdmsIcons.Download))
    }
}

@Composable
private fun PreviewBody(content: PreviewContent, state: PreviewUiState, top: Dp, onTap: () -> Unit, onAction: (PreviewAction) -> Unit) {
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val below = Modifier.fillMaxSize().padding(top = top, bottom = navigationBar)
    when (content) {
        is PreviewContent.Pdf -> PdfViewer(content, top, onTap)
        is PreviewContent.Image -> ImageViewer(content, top, navigationBar, onTap, onAction)
        is PreviewContent.Text -> Text(
            text = content.text,
            style = EdmsTheme.typography.mono,
            color = EdmsTheme.colors.text,
            modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onTap() } }.verticalScroll(rememberScrollState())
                .padding(top = top + EdmsTheme.spacing.md, start = EdmsTheme.spacing.lg, end = EdmsTheme.spacing.lg, bottom = navigationBar + EdmsTheme.spacing.xl),
        )
        is PreviewContent.External -> ExternalFile(content.kind, state, onAction, below)
        is PreviewContent.PdfProblem -> ErrorState(
            modifier = below,
            title = stringResource(Res.string.docs_preview_problem_title),
            message = stringResource(
                when (content.error) {
                    PdfError.PasswordProtected -> Res.string.docs_preview_pdf_password
                    PdfError.Corrupt -> Res.string.docs_preview_pdf_corrupt
                    PdfError.Unsupported -> Res.string.docs_preview_pdf_unsupported
                },
            ),
            onRetry = { onAction(PreviewAction.OpenInOtherApp) },
            retryLabel = stringResource(Res.string.docs_preview_open_in),
        )
    }
}

@Composable
private fun PdfViewer(content: PreviewContent.Pdf, top: Dp, onTap: () -> Unit) {
    val listState = rememberLazyListState()
    val page by remember {
        derivedStateOf {
            // Several short pages can share the screen, so the last one never reaches the top.
            val atEnd = listState.canScrollBackward && !listState.canScrollForward
            if (atEnd) listState.layoutInfo.totalItemsCount else listState.firstVisibleItemIndex + 1
        }
    }
    var indicatorHeight by remember { mutableIntStateOf(0) }
    // The indicator's measured height includes its margin and the navigation bar.
    val bottom = with(LocalDensity.current) { indicatorHeight.toDp() }
    val padding = PaddingValues(top = top + PAGE_GAP, bottom = bottom + PAGE_GAP)
    Box(Modifier.fillMaxSize()) {
        ZoomView(onTap = onTap, onZoom = listState::keepAnchored) { contentWidth, _, _ -> PdfPages(content.document, listState, contentWidth, padding) }
        Text(
            text = stringResource(Res.string.docs_preview_page_indicator, page.coerceAtMost(content.document.pageCount), content.document.pageCount),
            style = EdmsTheme.typography.label,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { indicatorHeight = it.height }
                .navigationBarsPadding()
                .padding(bottom = EdmsTheme.spacing.lg)
                .clip(EdmsTheme.shapes.pill)
                .background(Color.Black.copy(alpha = 0.7f))
                .padding(horizontal = EdmsTheme.spacing.md, vertical = EdmsTheme.spacing.xs),
        )
    }
}

@Composable
private fun ImageViewer(content: PreviewContent.Image, top: Dp, bottom: Dp, onTap: () -> Unit, onAction: (PreviewAction) -> Unit) {
    val decoder: ImageDecoder = koinInject()
    val decoded by produceState<ImageDecodeResult?>(null, content) { value = decoder.decode(content.bytes, maxDimensionPx = DECODE_LIMIT) }
    when (val result = decoded) {
        null -> SkeletonBox(Modifier.fillMaxSize())
        ImageDecodeResult.Failed -> ErrorState(
            modifier = Modifier.fillMaxSize().background(EdmsTheme.colors.background).padding(top = top, bottom = bottom),
            title = stringResource(Res.string.docs_preview_problem_title),
            message = stringResource(Res.string.docs_preview_image_failed),
            onRetry = { onAction(PreviewAction.OpenInOtherApp) },
            retryLabel = stringResource(Res.string.docs_preview_open_in),
        )
        is ImageDecodeResult.Decoded -> ZoomableImage(result.image, top, bottom, onTap)
    }
}

/** An image centred between the top bar and the navigation bar, scrollable once zoomed past that space. */
@Composable
private fun ZoomableImage(image: ImageBitmap, top: Dp, bottom: Dp, onTap: () -> Unit) {
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    val vertical = remember(scroll) { PendingScroll(scroll) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val topPx = with(density) { top.toPx() }
    val bottomPx = with(density) { bottom.toPx() }
    fun height(zoom: Float) = viewport.width * zoom * image.height / image.width
    fun lead(zoom: Float) = topPx + ((viewport.height - topPx - bottomPx - height(zoom)) / 2).coerceAtLeast(0f)
    fun total(zoom: Float) = max(viewport.height.toFloat(), height(zoom) + topPx + bottomPx).roundToInt()
    val description = stringResource(Res.string.docs_preview_image_description)
    ZoomView(
        onTap = onTap,
        onZoom = { change ->
            vertical.request(total(change.to)) { anchoredScroll(it, change.focus.y, change.factor, lead(change.from), lead(change.to)) }
        },
        modifier = Modifier.onSizeChanged { viewport = it },
    ) { contentWidth, viewportWidth, viewportHeight ->
        Box(Modifier.sizeIn(minWidth = viewportWidth, maxHeight = viewportHeight).verticalScroll(scroll)) {
            Box(
                Modifier
                    .onPlaced { vertical.onPlaced(it.size.height) }
                    .sizeIn(minWidth = viewportWidth, minHeight = viewportHeight)
                    .padding(top = top, bottom = bottom),
                contentAlignment = Alignment.Center,
            ) {
                Image(image, contentDescription = description, contentScale = ContentScale.FillWidth, modifier = Modifier.width(contentWidth))
            }
        }
    }
}

@Composable
private fun ExternalFile(kind: FileKind, state: PreviewUiState, onAction: (PreviewAction) -> Unit, modifier: Modifier) {
    Column(
        modifier.padding(horizontal = EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (kind == FileKind.OTHER) stringResource(Res.string.docs_preview_external_title_other) else stringResource(Res.string.docs_preview_external_title, kind.label()),
            style = EdmsTheme.typography.heading,
            color = EdmsTheme.colors.text,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(Res.string.docs_preview_external_message),
            style = EdmsTheme.typography.body,
            color = EdmsTheme.colors.textMuted,
            textAlign = TextAlign.Center,
        )
        EdmsButton(stringResource(Res.string.docs_preview_open_in), { onAction(PreviewAction.OpenInOtherApp) }, Modifier.fillMaxWidth(), loading = state.busy, leadingIcon = EdmsIcons.ExternalLink)
        if (state.canDownload) EdmsButton(stringResource(Res.string.docs_download), { onAction(PreviewAction.Download) }, Modifier.fillMaxWidth(), style = ButtonStyle.Secondary, enabled = !state.busy, leadingIcon = EdmsIcons.Download)
    }
}

private const val DECODE_LIMIT = 2048
