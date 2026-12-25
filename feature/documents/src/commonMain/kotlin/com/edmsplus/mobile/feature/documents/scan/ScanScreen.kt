package com.edmsplus.mobile.feature.documents.scan

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.SkeletonBox
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.platform.ImageDecodeResult
import com.edmsplus.mobile.core.platform.ImageDecoder
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_remove
import com.edmsplus.mobile.feature.documents.resources.docs_scan_add_page
import com.edmsplus.mobile.feature.documents.resources.docs_scan_move_down
import com.edmsplus.mobile.feature.documents.resources.docs_scan_move_up
import com.edmsplus.mobile.feature.documents.resources.docs_scan_name
import com.edmsplus.mobile.feature.documents.resources.docs_scan_page_label
import com.edmsplus.mobile.feature.documents.resources.docs_scan_photos_instead
import com.edmsplus.mobile.feature.documents.resources.docs_scan_problem_build
import com.edmsplus.mobile.feature.documents.resources.docs_scan_problem_none
import com.edmsplus.mobile.feature.documents.resources.docs_scan_problem_unreadable
import com.edmsplus.mobile.feature.documents.resources.docs_scan_starting
import com.edmsplus.mobile.feature.documents.resources.docs_scan_title
import com.edmsplus.mobile.feature.documents.resources.docs_scan_unavailable_message
import com.edmsplus.mobile.feature.documents.resources.docs_scan_unavailable_title
import com.edmsplus.mobile.feature.documents.resources.docs_scan_upload
import com.edmsplus.mobile.feature.documents.support.extensionLabel
import com.edmsplus.mobile.feature.documents.support.message
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** B7. The scanner itself is opened by the Route; this shows the explanation, or the pages to review. */
@Composable
fun ScanScreen(state: ScanUiState, onAction: (ScanAction) -> Unit) {
    EdmsScaffold(
        topBar = { EdmsTopBar(stringResource(Res.string.docs_scan_title), onBack = { onAction(ScanAction.Cancel) }) },
        bottomBar = {
            if (state.phase == ScanPhase.Review) BottomActionBar {
                EdmsButton(stringResource(Res.string.docs_scan_upload), { onAction(ScanAction.Upload) }, Modifier.weight(1f), enabled = state.canUpload, loading = state.building)
            }
        },
    ) { padding ->
        val modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())
            .consumeWindowInsets(padding).imePadding()
        when (val phase = state.phase) {
            ScanPhase.Scanning -> EmptyState(stringResource(Res.string.docs_scan_starting), modifier, icon = EdmsIcons.ScanLine)
            is ScanPhase.Unavailable -> Column(modifier) {
                EmptyState(
                    title = stringResource(Res.string.docs_scan_unavailable_title),
                    message = stringResource(Res.string.docs_scan_unavailable_message),
                    icon = EdmsIcons.ScanLine,
                    actionLabel = stringResource(Res.string.docs_scan_photos_instead),
                    onAction = { onAction(ScanAction.ChoosePhotos) },
                )
            }
            ScanPhase.Review -> ReviewPages(state, modifier, onAction)
        }
    }
}

@Composable
private fun ReviewPages(state: ScanUiState, modifier: Modifier, onAction: (ScanAction) -> Unit) {
    LazyColumn(modifier, contentPadding = PaddingValues(EdmsTheme.spacing.lg), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
        item(key = "name") {
            EdmsTextField(state.name, { onAction(ScanAction.NameChanged(it)) }, Modifier.fillMaxWidth(), label = stringResource(Res.string.docs_scan_name), error = state.nameError?.message(), trailing = extensionLabel("pdf"))
        }
        state.problem?.let { problem ->
            item(key = "problem") {
                InfoBanner(
                    stringResource(
                        when (problem) {
                            ScanProblem.NoPages -> Res.string.docs_scan_problem_none
                            ScanProblem.UnreadablePage -> Res.string.docs_scan_problem_unreadable
                            ScanProblem.CannotBuild -> Res.string.docs_scan_problem_build
                        },
                    ),
                    tone = Tone.Danger,
                )
            }
        }
        itemsIndexed(state.pages, key = { _, page -> page.id }) { index, page ->
            PageCard(index, state.pages.size, page, onAction)
        }
        if (state.canAddPage) item(key = "add") {
            EdmsButton(stringResource(Res.string.docs_scan_add_page), { onAction(ScanAction.AddPage) }, Modifier.fillMaxWidth(), style = ButtonStyle.Secondary, leadingIcon = EdmsIcons.Plus)
        }
    }
}

@Composable
private fun PageCard(index: Int, count: Int, page: ScanPage, onAction: (ScanAction) -> Unit) {
    EdmsCard(contentPadding = PaddingValues(EdmsTheme.spacing.md)) {
        Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md), verticalAlignment = Alignment.CenterVertically) {
            PageThumbnail(page, Modifier.size(width = 84.dp, height = 112.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.docs_scan_page_label, index + 1, count), style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text)
            }
            Column {
                EdmsIconButton(EdmsIcons.ArrowUp, stringResource(Res.string.docs_scan_move_up), { onAction(ScanAction.Move(page.id, -1)) }, enabled = index > 0)
                EdmsIconButton(EdmsIcons.ArrowDown, stringResource(Res.string.docs_scan_move_down), { onAction(ScanAction.Move(page.id, 1)) }, enabled = index < count - 1)
            }
            EdmsIconButton(EdmsIcons.Trash, stringResource(Res.string.docs_remove), { onAction(ScanAction.Delete(page.id)) }, tint = EdmsTheme.colors.danger.content)
        }
    }
}

@Composable
private fun PageThumbnail(page: ScanPage, modifier: Modifier) {
    val decoder: ImageDecoder = koinInject()
    val bitmap: ImageBitmap? by produceState<ImageBitmap?>(null, page.id) {
        value = (decoder.decode(page.jpeg, maxDimensionPx = 400) as? ImageDecodeResult.Decoded)?.image
    }
    Box(modifier.clip(EdmsTheme.shapes.small)) {
        val image = bitmap
        if (image == null) SkeletonBox(Modifier.fillMaxSize()) else Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}
