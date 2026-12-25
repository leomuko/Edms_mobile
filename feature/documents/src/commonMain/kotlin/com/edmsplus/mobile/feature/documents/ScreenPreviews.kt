package com.edmsplus.mobile.feature.documents

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.documents.FileDetail
import com.edmsplus.mobile.core.domain.documents.FileHit
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.documents.Folder
import com.edmsplus.mobile.core.domain.documents.FolderContent
import com.edmsplus.mobile.core.domain.documents.ItemPermissions
import com.edmsplus.mobile.core.domain.documents.SearchResults
import com.edmsplus.mobile.core.domain.documents.TextHit
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.navigation.FolderPickerPurpose
import com.edmsplus.mobile.feature.documents.browse.BrowseScreen
import com.edmsplus.mobile.feature.documents.browse.BrowseUiState
import com.edmsplus.mobile.feature.documents.detail.DetailUiState
import com.edmsplus.mobile.feature.documents.detail.FileDetailScreen
import com.edmsplus.mobile.feature.documents.picker.FolderPickerScreen
import com.edmsplus.mobile.feature.documents.picker.PickerUiState
import com.edmsplus.mobile.feature.documents.preview.PreviewContent
import com.edmsplus.mobile.feature.documents.preview.PreviewScreen
import com.edmsplus.mobile.feature.documents.preview.PreviewUiState
import com.edmsplus.mobile.feature.documents.scan.ScanPhase
import com.edmsplus.mobile.feature.documents.scan.ScanScreen
import com.edmsplus.mobile.feature.documents.scan.ScanUiState
import com.edmsplus.mobile.feature.documents.search.SearchScreen
import com.edmsplus.mobile.feature.documents.search.SearchUiState
import com.edmsplus.mobile.feature.documents.support.JobState
import com.edmsplus.mobile.feature.documents.support.UploadJob
import com.edmsplus.mobile.feature.documents.upload.Destination
import com.edmsplus.mobile.feature.documents.upload.UploadPhase
import com.edmsplus.mobile.feature.documents.upload.UploadScreen
import com.edmsplus.mobile.feature.documents.upload.UploadUiState
import kotlin.time.Instant
import org.jetbrains.compose.ui.tooling.preview.Preview

private val Sample = Person(UserNo(1), "Amara Okello", "amara.okello@example.com", "Operations Manager", "Operations", DepartmentId(1), 1)
private val SampleTime = Instant.parse("2026-12-20T09:30:00Z")

private fun sampleFolder(id: String, name: String, items: Int) =
    Folder(FolderId(id), name, FolderId.Root, SampleTime, Sample, items, ItemPermissions.Owner)

private fun sampleFile(id: String, name: String, size: Long) = FileItem(
    FileId(id), name, FileKind.fromFileName(name), size, FolderId("finance"), SampleTime, SampleTime, Sample, Sample, 3, ItemPermissions.Owner,
)

private val SampleFiles = listOf(
    sampleFile("a", "Travel policy.pdf", 184_000),
    sampleFile("b", "Quarterly budget review with a very long working title.xlsx", 2_400_000),
)

private val SampleContent = FolderContent(
    folder = sampleFolder("finance", "Finance", 4),
    breadcrumbs = emptyList(),
    folders = listOf(sampleFolder("budgets", "Budgets", 6), sampleFolder("tax", "Tax", 0)),
    files = SampleFiles,
    folderCount = 2,
    fileCount = 2,
)

@Composable
private fun BrowseSample(dark: Boolean, folderId: FolderId) = EdmsTheme(darkTheme = dark) {
    BrowseScreen(
        state = BrowseUiState(folderId, content = LoadState.Content(SampleContent), recent = LoadState.Content(SampleFiles)),
        snackbarHost = remember { SnackbarHostState() },
        onAction = {},
        onBack = {},
    )
}

@Preview
@Composable
private fun DocumentsRootLightPreview() = BrowseSample(dark = false, FolderId.Root)

@Preview
@Composable
private fun FolderDarkPreview() = BrowseSample(dark = true, FolderId("finance"))

@Composable
private fun DetailSample(dark: Boolean) = EdmsTheme(darkTheme = dark) {
    FileDetailScreen(
        state = DetailUiState(file = LoadState.Content(FileDetail(SampleFiles.first(), emptyList()))),
        snackbarHost = remember { SnackbarHostState() },
        onBack = {},
        onAction = {},
    )
}

@Preview
@Composable
private fun FileDetailLightPreview() = DetailSample(dark = false)

@Preview
@Composable
private fun FileDetailDarkPreview() = DetailSample(dark = true)

@Composable
private fun UploadSample(dark: Boolean) = EdmsTheme(darkTheme = dark) {
    val jobs = listOf(
        UploadJob(1, "Invoice.pdf", 84_000, FolderId.Root, JobState.Running(0.6f)),
        UploadJob(2, "Site photo.jpg", 1_200_000, FolderId.Root, JobState.Cancelled),
    )
    UploadScreen(
        state = UploadUiState(UploadPhase.Progress(jobs.map { it.id }), Destination(FolderId("finance"), "Finance", true), jobs = jobs),
        snackbarHost = remember { SnackbarHostState() },
        onAction = {},
    )
}

@Preview
@Composable
private fun UploadLightPreview() = UploadSample(dark = false)

@Preview
@Composable
private fun UploadDarkPreview() = UploadSample(dark = true)

@Composable
private fun SearchSample(dark: Boolean) = EdmsTheme(darkTheme = dark) {
    val results = SearchResults(
        query = "travel",
        folders = emptyList(),
        files = listOf(FileHit(SampleFiles.first(), "Finance", listOf(0..5))),
        textHits = listOf(TextHit(SampleFiles.first(), "Finance", 2, "Travel must be booked in advance.", listOf(0..5))),
    )
    SearchScreen(SearchUiState(query = "travel", results = LoadState.Content(results)), onBack = {}, onAction = {})
}

@Preview
@Composable
private fun SearchLightPreview() = SearchSample(dark = false)

@Preview
@Composable
private fun SearchDarkPreview() = SearchSample(dark = true)

@Composable
private fun PickerSample(dark: Boolean) = EdmsTheme(darkTheme = dark) {
    FolderPickerScreen(
        state = PickerUiState(FolderPickerPurpose.Move, content = LoadState.Content(SampleContent)),
        snackbarHost = remember { SnackbarHostState() },
        onAction = {},
    )
}

@Preview
@Composable
private fun FolderPickerLightPreview() = PickerSample(dark = false)

@Preview
@Composable
private fun FolderPickerDarkPreview() = PickerSample(dark = true)

@Composable
private fun OfficePreviewSample(dark: Boolean) = EdmsTheme(darkTheme = dark) {
    PreviewScreen(
        state = PreviewUiState("Budget.xlsx", LoadState.Content(PreviewContent.External(FileKind.EXCEL)), canDownload = true),
        snackbarHost = remember { SnackbarHostState() },
        onBack = {},
        onAction = {},
    )
}

@Preview
@Composable
private fun OfficeFileLightPreview() = OfficePreviewSample(dark = false)

@Preview
@Composable
private fun OfficeFileDarkPreview() = OfficePreviewSample(dark = true)

@Composable
private fun ScanSample(dark: Boolean) = EdmsTheme(darkTheme = dark) {
    ScanScreen(ScanUiState(phase = ScanPhase.Unavailable(null), name = "Scan 23 Dec 2026"), onAction = {})
}

@Preview
@Composable
private fun ScanLightPreview() = ScanSample(dark = false)

@Preview
@Composable
private fun ScanDarkPreview() = ScanSample(dark = true)
