package com.edmsplus.mobile.feature.workflows.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.SignaturePoint
import com.edmsplus.mobile.core.designsystem.components.SignatureStroke
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.profile.StrokePoint
import com.edmsplus.mobile.core.domain.workflows.WorkflowList
import com.edmsplus.mobile.core.domain.workflows.WorkflowScope
import com.edmsplus.mobile.core.domain.workflows.WorkflowType
import com.edmsplus.mobile.core.platform.PdfDocument
import com.edmsplus.mobile.core.platform.PdfPageResult
import com.edmsplus.mobile.core.platform.PdfPageSize
import com.edmsplus.mobile.feature.workflows.detail.DecisionKind
import com.edmsplus.mobile.feature.workflows.detail.DecisionSheetState
import com.edmsplus.mobile.feature.workflows.detail.StageOption
import com.edmsplus.mobile.feature.workflows.detail.WorkflowDetailScreen
import com.edmsplus.mobile.feature.workflows.detail.WorkflowDetailUiState
import com.edmsplus.mobile.feature.workflows.detail.components.DecisionSheet
import com.edmsplus.mobile.feature.workflows.list.WorkflowListScreen
import com.edmsplus.mobile.feature.workflows.list.WorkflowListUiState
import com.edmsplus.mobile.feature.workflows.sign.PlacementBox
import com.edmsplus.mobile.feature.workflows.sign.SignDocumentState
import com.edmsplus.mobile.feature.workflows.sign.SignScreen
import com.edmsplus.mobile.feature.workflows.sign.SignSetup
import com.edmsplus.mobile.feature.workflows.sign.SignTarget
import com.edmsplus.mobile.feature.workflows.sign.SignUiState
import com.edmsplus.mobile.feature.workflows.sign.SignatureState
import com.edmsplus.mobile.feature.workflows.signature.CreateSignatureScreen
import com.edmsplus.mobile.feature.workflows.signature.CreateSignatureUiState
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
private fun Themed(dark: Boolean, content: @Composable () -> Unit) {
    EdmsTheme(darkTheme = dark) { Box(Modifier.background(EdmsTheme.colors.background)) { content() } }
}

private val listState: WorkflowListUiState
    get() {
        val items = listOf(PreviewData.workflow(), PreviewData.workflow(WorkflowType.ESIGN))
        val counts = WorkflowScope.entries.associateWith { 2 }
        return WorkflowListUiState(content = LoadState.Content(WorkflowList(items, counts)), counts = counts)
    }

@Composable
private fun ListPreview(dark: Boolean) = Themed(dark) { WorkflowListScreen(listState, {}, {}) }

@Preview
@Composable
private fun WorkflowListLight() = ListPreview(false)

@Preview
@Composable
private fun WorkflowListDark() = ListPreview(true)

@Composable
private fun DetailPreview(dark: Boolean) = Themed(dark) {
    WorkflowDetailScreen(
        state = WorkflowDetailUiState(workflow = LoadState.Content(PreviewData.workflow()), me = PreviewData.me.userNo),
        onAction = {},
        onBack = {},
        onOpenFile = { _: FileId -> },
        onReviewAndSign = {},
        snackbarHostState = remember { SnackbarHostState() },
    )
}

@Preview
@Composable
private fun WorkflowDetailLight() = DetailPreview(false)

@Preview
@Composable
private fun WorkflowDetailDark() = DetailPreview(true)

@Composable
private fun SheetPreview(dark: Boolean, kind: DecisionKind) = Themed(dark) {
    val workflow = PreviewData.workflow()
    val sheet = DecisionSheetState(
        kind = kind,
        stageNo = 2,
        stageName = "Finance sign-off",
        sendBackOptions = listOf(StageOption(1, "Budget review", "Zainab Idowu")),
        comment = "Please check the rate again.",
    )
    DecisionSheet(sheet, workflow, LoadState.Content(listOf(PreviewData.owner)), PreviewData.me.userNo) {}
}

@Preview
@Composable
private fun RejectSheetLight() = SheetPreview(false, DecisionKind.Reject)

@Preview
@Composable
private fun RejectSheetDark() = SheetPreview(true, DecisionKind.Reject)

@Preview
@Composable
private fun SendBackSheetLight() = SheetPreview(false, DecisionKind.SendBack)

@Preview
@Composable
private fun ApproveSheetDark() = SheetPreview(true, DecisionKind.Approve)

private class PreviewPdf : PdfDocument {
    override val pageCount = 2
    override val pageSizes = List(2) { PdfPageSize(595f, 842f) }
    override suspend fun renderPage(pageIndex: Int, widthPx: Int): PdfPageResult = PdfPageResult.Failed
    override fun close() = Unit
}

private val previewInk = SignatureArtwork.Drawn(listOf(listOf(StrokePoint(0.1f, 0.6f), StrokePoint(0.4f, 0.2f), StrokePoint(0.9f, 0.7f))))

@Composable
private fun SignPreview(dark: Boolean) = Themed(dark) {
    SignScreen(
        state = SignUiState(
            title = "Office lease renewal",
            setup = SignSetup.Ready,
            targets = listOf(SignTarget(FileId("f1"), "Lease agreement.pdf"), SignTarget(FileId("f3"), "Parking addendum.pdf")),
            document = SignDocumentState.Ready(PreviewPdf()),
            signature = SignatureState.Ready(previewInk),
            box = PlacementBox(0.55f, 0.8f, 0.3f),
            signerName = PreviewData.me.name,
        ),
        onAction = {},
        onBack = {},
        onCreateSignature = {},
        snackbarHostState = remember { SnackbarHostState() },
    )
}

@Preview
@Composable
private fun SignLight() = SignPreview(false)

@Preview
@Composable
private fun SignDark() = SignPreview(true)

@Composable
private fun CreateSignaturePreview(dark: Boolean) = Themed(dark) {
    CreateSignatureScreen(
        state = CreateSignatureUiState(
            saved = LoadState.Content(null),
            strokes = listOf(SignatureStroke(listOf(SignaturePoint(0.1f, 0.6f), SignaturePoint(0.5f, 0.3f), SignaturePoint(0.9f, 0.6f)))),
        ),
        returnToSigning = true,
        onAction = {},
        onChooseImage = {},
        onBack = {},
        snackbarHostState = remember { SnackbarHostState() },
    )
}

@Preview
@Composable
private fun CreateSignatureLight() = CreateSignaturePreview(false)

@Preview
@Composable
private fun CreateSignatureDark() = CreateSignaturePreview(true)
