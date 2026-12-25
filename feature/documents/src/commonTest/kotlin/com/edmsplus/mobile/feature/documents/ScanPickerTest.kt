@file:OptIn(ExperimentalCoroutinesApi::class)

package com.edmsplus.mobile.feature.documents

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.DestinationCheck
import com.edmsplus.mobile.core.domain.documents.NameError
import com.edmsplus.mobile.core.navigation.FolderPicked
import com.edmsplus.mobile.core.navigation.FolderPickerPurpose
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.core.platform.ImagesToPdf
import com.edmsplus.mobile.core.platform.PdfBuildResult
import com.edmsplus.mobile.core.platform.ScanResult
import com.edmsplus.mobile.core.platform.ScannedDocument
import com.edmsplus.mobile.feature.documents.picker.FolderPickerArgs
import com.edmsplus.mobile.feature.documents.picker.FolderPickerViewModel
import com.edmsplus.mobile.feature.documents.picker.PickerAction
import com.edmsplus.mobile.feature.documents.picker.PickerEffect
import com.edmsplus.mobile.feature.documents.scan.ScanAction
import com.edmsplus.mobile.feature.documents.scan.ScanEffect
import com.edmsplus.mobile.feature.documents.scan.ScanPhase
import com.edmsplus.mobile.feature.documents.scan.ScanProblem
import com.edmsplus.mobile.feature.documents.scan.ScanViewModel
import com.edmsplus.mobile.feature.documents.support.PickedSourceHolder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

private class FixedClock : Clock {
    override fun now(): Instant = Instant.parse("2026-12-23T12:00:00Z")
}

private class FakeImagesToPdf(var result: PdfBuildResult = PdfBuildResult.Built(byteArrayOf(1, 2, 3))) : ImagesToPdf {
    var pages: List<ByteArray> = emptyList()
    override suspend fun shrink(photo: ByteArray): ByteArray? = photo

    override suspend fun build(pages: List<ByteArray>): PdfBuildResult {
        this.pages = pages
        return result
    }
}

private fun page(byte: Byte) = byteArrayOf(byte)

internal class ScanViewModelTest : MainDispatcherTest() {
    private val pdf = FakeImagesToPdf()
    private val holder = PickedSourceHolder()
    private fun viewModel() = ScanViewModel(FixedClock(), pdf, holder)
    private fun scanned(vararg pages: Byte) = ScanAction.ScanFinished(ScanResult.Scanned(ScannedDocument(pages.map(::page), null)))

    @Test
    fun opensTheScannerAndNamesTheScanWithTodaysDate() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test { assertEquals(ScanEffect.RequestScan(20), awaitItem()) }
        assertEquals("Scan 23 Dec 2026", vm.state.value.name)
        assertEquals(ScanPhase.Scanning, vm.state.value.phase)
    }

    @Test
    fun scannedPagesAreReviewed() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(scanned(1, 2, 3))
        assertEquals(ScanPhase.Review, vm.state.value.phase)
        assertEquals(3, vm.state.value.pages.size)
    }

    @Test
    fun pagesCanBeReorderedDeletedAndAdded() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(scanned(1, 2, 3))
        val ids = vm.state.value.pages.map { it.id }

        vm.onAction(ScanAction.Move(ids[2], -1))
        assertEquals(listOf(ids[0], ids[2], ids[1]), vm.state.value.pages.map { it.id })
        vm.onAction(ScanAction.Move(ids[0], -1))
        assertEquals(listOf(ids[0], ids[2], ids[1]), vm.state.value.pages.map { it.id }, "the first page cannot move up")

        vm.onAction(ScanAction.Delete(ids[2]))
        assertEquals(listOf(ids[0], ids[1]), vm.state.value.pages.map { it.id })

        vm.onAction(scanned(9))
        assertEquals(3, vm.state.value.pages.size)
    }

    @Test
    fun uploadBuildsOnePdfInPageOrderAndHandsItOver() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(scanned(1, 2))
        val ids = vm.state.value.pages.map { it.id }
        vm.onAction(ScanAction.Move(ids[1], -1))
        vm.onAction(ScanAction.NameChanged("Signed lease"))
        vm.effects.test {
            awaitItem() // the scanner request
            vm.onAction(ScanAction.Upload)
            advanceUntilIdle()
            assertEquals(ScanEffect.OpenUpload, awaitItem())
        }
        assertEquals(listOf<Byte>(2, 1), pdf.pages.map { it[0] })
        val handed = holder.take()?.single()
        assertEquals("Signed lease.pdf", handed?.name)
        assertEquals("application/pdf", handed?.mimeType)
    }

    @Test
    fun anUnreadablePageIsExplainedAndNothingIsHandedOver() = runTest(dispatcher) {
        pdf.result = PdfBuildResult.UnreadablePage(1)
        val vm = viewModel()
        vm.onAction(scanned(1, 2))
        vm.onAction(ScanAction.Upload)
        advanceUntilIdle()
        assertEquals(ScanProblem.UnreadablePage, vm.state.value.problem)
        assertNull(holder.take())
    }

    @Test
    fun theScannersOwnPdfIsUsedWhenBuildingIsUnavailableAndPagesAreUntouched() = runTest(dispatcher) {
        pdf.result = PdfBuildResult.Unavailable
        val vm = viewModel()
        vm.onAction(ScanAction.ScanFinished(ScanResult.Scanned(ScannedDocument(listOf(page(1)), byteArrayOf(7)))))
        vm.onAction(ScanAction.Upload)
        advanceUntilIdle()
        assertEquals(1, holder.take()?.single()?.sizeBytes?.toInt())
    }

    @Test
    fun withoutAScannerThePhotoFallbackIsOffered() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ScanAction.ScanFinished(ScanResult.Unavailable("No Play services")))
        assertEquals(ScanPhase.Unavailable("No Play services"), vm.state.value.phase)
        vm.effects.test {
            awaitItem()
            vm.onAction(ScanAction.ChoosePhotos)
            assertEquals(ScanEffect.PickPhotos, awaitItem())
        }
        vm.onAction(ScanAction.PhotosPicked(listOf(page(5))))
        assertEquals(ScanPhase.Review, vm.state.value.phase)
        assertEquals(1, vm.state.value.pages.size)
    }

    @Test
    fun cancellingTheScannerBeforeAnyPageClosesTheScreen() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            awaitItem()
            vm.onAction(ScanAction.ScanFinished(ScanResult.Cancelled))
            assertEquals(ScanEffect.Close, awaitItem())
        }
    }

    @Test
    fun theNameIsValidated() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(scanned(1))
        vm.onAction(ScanAction.NameChanged("a/b"))
        assertEquals(NameError.INVALID_CHARACTERS, vm.state.value.nameError)
        assertTrue(!vm.state.value.canUpload)
    }
}

internal class FolderPickerViewModelTest : MainDispatcherTest() {
    private val repo = FakeDocumentsRepository()
    private val results = NavResults()
    private val finance = folder("finance", "Finance")
    private val budgets = folder("budgets", "Budgets", parent = "finance")

    init {
        repo.world[FolderId.Root] = LoadState.Content(content(folders = listOf(finance)))
        repo.world[FolderId("finance")] = LoadState.Content(content(finance, folders = listOf(budgets), files = listOf(file("plan", folder = "finance"))))
        repo.world[FolderId("budgets")] = LoadState.Content(content(budgets))
    }

    private fun viewModel(
        purpose: FolderPickerPurpose = FolderPickerPurpose.Move,
        start: String? = null,
        exclude: String? = null,
    ) = FolderPickerViewModel(FolderPickerArgs("req-1", purpose, start, exclude), repo, results)

    @Test
    fun choosingSendsTheAnswerWithTheRequestIdAndCloses() = runTest(dispatcher) {
        val vm = viewModel(start = "finance")
        advanceUntilIdle()
        assertEquals(DestinationCheck.Allowed, vm.state.value.check)
        val answer = kotlinx.coroutines.CompletableDeferred<FolderPicked>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { answer.complete(results.of<FolderPicked>().first()) }
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(PickerAction.Choose)
            assertEquals(PickerEffect.Close, awaitItem())
        }
        assertEquals(FolderPicked("req-1", "finance"), answer.await())
    }

    @Test
    fun theTopLevelIsAnsweredWithNull() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val answer = kotlinx.coroutines.CompletableDeferred<FolderPicked>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { answer.complete(results.of<FolderPicked>().first()) }
        advanceUntilIdle()
        vm.onAction(PickerAction.Choose)
        assertNull(answer.await().folderId)
    }

    @Test
    fun hereIsOffWithAReasonWhereTheMoveIsNotAllowed() = runTest(dispatcher) {
        repo.destinationCheck = { _, id -> if (id == FolderId("finance")) DestinationCheck.SameFolder else DestinationCheck.Allowed }
        val vm = viewModel(start = "finance", exclude = "plan")
        advanceUntilIdle()
        assertEquals(DestinationCheck.SameFolder, vm.state.value.check)
        vm.effects.test {
            vm.onAction(PickerAction.Choose)
            expectNoEvents()
        }
    }

    @Test
    fun anItemInsideItselfIsRefused() = runTest(dispatcher) {
        repo.destinationCheck = { items, id -> if (items.isNotEmpty() && id == FolderId("budgets")) DestinationCheck.InsideItself else DestinationCheck.Allowed }
        val vm = viewModel(start = "budgets", exclude = "finance")
        advanceUntilIdle()
        assertEquals(DestinationCheck.InsideItself, vm.state.value.check)
    }

    @Test
    fun uploadDestinationsAreCheckedForPermissionOnly() = runTest(dispatcher) {
        var asked: List<*>? = null
        repo.destinationCheck = { items, _ -> asked = items; DestinationCheck.NoPermission }
        val vm = viewModel(purpose = FolderPickerPurpose.UploadDestination, start = "finance")
        advanceUntilIdle()
        assertEquals(emptyList<Any>(), asked)
        assertEquals(DestinationCheck.NoPermission, vm.state.value.check)
    }

    @Test
    fun browsingDownAndUpAndOutFromTheTop() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(PickerAction.Open(FolderId("finance")))
        advanceUntilIdle()
        assertEquals(FolderId("finance"), vm.state.value.current)
        vm.onAction(PickerAction.Up)
        advanceUntilIdle()
        assertEquals(FolderId.Root, vm.state.value.current)
        vm.effects.test {
            vm.onAction(PickerAction.Up)
            assertEquals(PickerEffect.Close, awaitItem())
        }
    }

    @Test
    fun newFolderIsCreatedInTheFolderBeingBrowsed() = runTest(dispatcher) {
        val vm = viewModel(start = "finance")
        advanceUntilIdle()
        vm.onAction(PickerAction.OpenNewFolder)
        vm.onAction(PickerAction.NameChanged("Budgets"))
        assertEquals(NameError.DUPLICATE, vm.state.value.nameField.error)
        vm.onAction(PickerAction.NameChanged("Archive"))
        vm.onAction(PickerAction.CreateFolder)
        advanceUntilIdle()
        assertEquals(listOf(FolderId("finance") to "Archive"), repo.created)
        assertTrue(!vm.state.value.newFolderOpen)
    }
}
