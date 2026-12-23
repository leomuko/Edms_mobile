@file:OptIn(ExperimentalCoroutinesApi::class)

package com.edmsplus.mobile.feature.documents

import androidx.compose.ui.graphics.ImageBitmap
import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.FileDetail
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.documents.FilePreview
import com.edmsplus.mobile.core.domain.documents.ItemPermissions
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.domain.documents.ShareInfo
import com.edmsplus.mobile.core.navigation.FolderPicked
import com.edmsplus.mobile.core.navigation.FolderPicker
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.core.platform.ClipboardService
import com.edmsplus.mobile.core.platform.PdfDocument
import com.edmsplus.mobile.core.platform.PdfError
import com.edmsplus.mobile.core.platform.PdfOpenResult
import com.edmsplus.mobile.core.platform.PdfPageResult
import com.edmsplus.mobile.core.platform.PdfPageSize
import com.edmsplus.mobile.core.platform.PdfRenderer
import com.edmsplus.mobile.core.platform.SaveResult
import com.edmsplus.mobile.core.platform.ShareResult
import com.edmsplus.mobile.core.platform.Sharer
import com.edmsplus.mobile.feature.documents.detail.DetailAction
import com.edmsplus.mobile.feature.documents.detail.DetailDialog
import com.edmsplus.mobile.feature.documents.detail.DetailEffect
import com.edmsplus.mobile.feature.documents.detail.DetailMessage
import com.edmsplus.mobile.feature.documents.detail.FileDetailViewModel
import com.edmsplus.mobile.feature.documents.preview.PreviewAction
import com.edmsplus.mobile.feature.documents.preview.PreviewContent
import com.edmsplus.mobile.feature.documents.preview.PreviewMessage
import com.edmsplus.mobile.feature.documents.preview.PreviewViewModel
import com.edmsplus.mobile.feature.documents.support.DeleteNotices
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

internal class FakeSharer(var share: ShareResult = ShareResult.Launched, var save: SaveResult = SaveResult.Saved("Plan.pdf")) : Sharer {
    val shared = mutableListOf<String>()
    val opened = mutableListOf<String>()
    override suspend fun shareFile(bytes: ByteArray, fileName: String, mimeType: String): ShareResult {
        shared += fileName
        return share
    }
    override fun shareText(text: String, subject: String?): ShareResult = share
    override suspend fun openInOtherApp(bytes: ByteArray, fileName: String, mimeType: String): ShareResult {
        opened += fileName
        return share
    }
    override suspend fun saveToDownloads(bytes: ByteArray, fileName: String, mimeType: String): SaveResult = save
    override suspend fun cleanUp() = Unit
}

internal class FakeClipboard(override val showsSystemConfirmation: Boolean = false) : ClipboardService {
    var copied: String? = null
    override fun copy(text: String, sensitive: Boolean, label: String) {
        copied = text
    }
}

private class FakePdf : PdfDocument {
    var closed = false
    override val pageCount = 1
    override val pageSizes = listOf(PdfPageSize(100f, 140f))
    override suspend fun renderPage(pageIndex: Int, widthPx: Int): PdfPageResult = PdfPageResult.Rendered(ImageBitmap(1, 1))
    override fun close() {
        closed = true
    }
}

private fun detailOf(permissions: ItemPermissions = ItemPermissions.Owner) =
    LoadState.Content(FileDetail(file("plan", "Plan.pdf", "finance", permissions), emptyList()))

internal class FileDetailViewModelTest : MainDispatcherTest() {
    private val repo = FakeDocumentsRepository().apply {
        files.value = detailOf()
        world[FolderId("legal")] = LoadState.Content(content(folder("legal", "Legal"), files = listOf(file("x", "Plan.pdf", "legal"))))
    }
    private val sharer = FakeSharer()
    private val clipboard = FakeClipboard()
    private val results = NavResults()
    private val notices = DeleteNotices()
    private fun viewModel() = FileDetailViewModel("plan", repo, sharer, clipboard, results, notices)

    @Test
    fun deletingPostsAnUndoNoticeAndCloses() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(DetailAction.ConfirmDelete)
            assertEquals(DetailDialog.Delete, vm.state.value.dialog)
            vm.onAction(DetailAction.Delete)
            advanceUntilIdle()
            assertEquals(DetailEffect.Close, awaitItem())
        }
        assertEquals("Plan.pdf", notices.notices.first().firstName)
    }

    @Test
    fun actionsWithoutPermissionDoNothing() = runTest(dispatcher) {
        repo.files.value = detailOf(ItemPermissions.Viewer)
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(DetailAction.OpenShare)
        vm.onAction(DetailAction.OpenRename)
        vm.onAction(DetailAction.ConfirmDelete)
        assertNull(vm.state.value.dialog)
    }

    @Test
    fun aDownloadConfirmsTheSavedName() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(DetailAction.Download)
            advanceUntilIdle()
            assertEquals(DetailEffect.Message(DetailMessage.Downloaded("Plan.pdf")), awaitItem())
        }
    }

    @Test
    fun copyingTheLinkConfirmsWhenTheSystemDoesNot() = runTest(dispatcher) {
        repo.shareInfoResult = DataResult.Success(ShareInfo("https://edms.example.com/files/plan", null, emptyList()))
        val vm = viewModel()
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(DetailAction.OpenShare)
            advanceUntilIdle()
            vm.onAction(DetailAction.CopyLink)
            assertEquals(DetailEffect.Message(DetailMessage.LinkCopied), awaitItem())
        }
        assertEquals("https://edms.example.com/files/plan", clipboard.copied)
    }

    @Test
    fun movingOntoTheSameNameIsBlocked() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(DetailAction.StartMove)
        val key = (vm.effects.first() as DetailEffect.Navigate).key as FolderPicker
        results.send(FolderPicked(key.requestId, "legal"))
        advanceUntilIdle()
        assertEquals(DetailDialog.Blocked(listOf("Plan.pdf"), "Legal"), vm.state.value.dialog)
        assertEquals(emptyList<Pair<List<ItemRef>, FolderId>>(), repo.moved)
    }
}

internal class PreviewViewModelTest : MainDispatcherTest() {
    private val repo = FakeDocumentsRepository().apply { files.value = detailOf() }
    private val sharer = FakeSharer()
    private val documents = mutableListOf<FakePdf>()
    private var error: PdfError? = null
    private val renderer = object : PdfRenderer {
        override suspend fun open(bytes: ByteArray): PdfOpenResult =
            error?.let { PdfOpenResult.Failed(it) } ?: PdfOpenResult.Opened(FakePdf().also { documents += it })
    }
    private val pdf = DataResult.Success(FilePreview.Pdf(FileContent.Bytes(ByteArray(1), "application/pdf")))
    private fun viewModel() = PreviewViewModel("plan", null, repo, renderer, sharer)

    private fun PreviewViewModel.content() = (state.value.content as LoadState.Content).value

    @Test
    fun aPdfIsOpenedAndTheOldOneClosedOnReload() = runTest(dispatcher) {
        repo.preview = pdf
        val vm = viewModel()
        advanceUntilIdle()
        assertIs<PreviewContent.Pdf>(vm.content())
        vm.onAction(PreviewAction.Retry)
        advanceUntilIdle()
        assertTrue(documents.first().closed)
        assertTrue(!documents.last().closed)
    }

    @Test
    fun aProtectedPdfIsExplained() = runTest(dispatcher) {
        repo.preview = pdf
        error = PdfError.PasswordProtected
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(PreviewContent.PdfProblem(PdfError.PasswordProtected), vm.content())
    }

    @Test
    fun officeFilesAreOfferedToAnotherApp() = runTest(dispatcher) {
        repo.preview = DataResult.Success(FilePreview.External(FileKind.WORD))
        sharer.share = ShareResult.NoAppAvailable
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(PreviewContent.External(FileKind.WORD), vm.content())
        vm.messages.test {
            vm.onAction(PreviewAction.OpenInOtherApp)
            advanceUntilIdle()
            assertEquals(PreviewMessage.NoAppToOpen, awaitItem())
        }
        assertEquals(listOf("Plan.pdf"), sharer.opened)
    }

    @Test
    fun aFailedLoadShowsTheError() = runTest(dispatcher) {
        repo.preview = DataResult.Failure(DataError.Offline)
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(LoadState.Failed(DataError.Offline), vm.state.value.content)
    }
}
