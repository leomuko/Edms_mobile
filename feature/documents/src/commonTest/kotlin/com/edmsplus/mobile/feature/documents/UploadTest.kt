@file:OptIn(ExperimentalCoroutinesApi::class)

package com.edmsplus.mobile.feature.documents

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.NameError
import com.edmsplus.mobile.core.domain.documents.UploadState
import com.edmsplus.mobile.core.navigation.FolderPicked
import com.edmsplus.mobile.core.navigation.FolderPicker
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.core.platform.PickResult
import com.edmsplus.mobile.core.platform.PickedFile
import com.edmsplus.mobile.feature.documents.support.IntakeOutcome
import com.edmsplus.mobile.feature.documents.support.JobState
import com.edmsplus.mobile.feature.documents.support.PickedSourceHolder
import com.edmsplus.mobile.feature.documents.support.UploadManager
import com.edmsplus.mobile.feature.documents.support.UploadSource
import com.edmsplus.mobile.feature.documents.upload.ReviewItem
import com.edmsplus.mobile.feature.documents.upload.UploadAction
import com.edmsplus.mobile.feature.documents.upload.UploadEffect
import com.edmsplus.mobile.feature.documents.upload.UploadPhase
import com.edmsplus.mobile.feature.documents.upload.UploadUiState
import com.edmsplus.mobile.feature.documents.upload.UploadViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

internal fun source(name: String, size: Int = 10) = UploadSource.of(name, ByteArray(size), "application/pdf")

/** Not `backgroundScope`: `advanceUntilIdle` does not wait for background work, and these tests need it to finish. */
internal fun TestScope.scope() = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))

internal class PickedSourceHolderTest {
    @Test
    fun pickedFilesAreTakenOnce() {
        val holder = PickedSourceHolder()
        holder.put(listOf(source("a.pdf"), source("b.pdf")))
        assertEquals(listOf("a.pdf", "b.pdf"), holder.take()?.map { it.name })
        assertNull(holder.take())
    }

    @Test
    fun anEmptyHandOverIsNothing() {
        val holder = PickedSourceHolder()
        holder.put(emptyList())
        assertNull(holder.take())
    }

    @Test
    fun aNewHandOverReplacesAnUntakenOne() {
        val holder = PickedSourceHolder()
        holder.put(listOf(source("old.pdf")))
        holder.put(listOf(source("new.pdf")))
        assertEquals(listOf("new.pdf"), holder.take()?.map { it.name })
    }

    @Test
    fun pickerResultsAreMappedToWhatToDoNext() {
        val holder = PickedSourceHolder()
        val file = PickedFile("x.pdf", 3, "application/pdf") { ByteArray(3) }
        assertEquals(IntakeOutcome.Handed, holder.accept(PickResult.Picked(listOf(file))))
        assertEquals(1, holder.take()?.size)
        assertEquals(IntakeOutcome.Nothing, holder.accept(PickResult.Cancelled))
        assertEquals(IntakeOutcome.Unavailable, holder.accept(PickResult.Unavailable))
        assertNull(holder.take())
    }

    @Test
    fun sourcesReadTheirBytesWhenAsked() = runTest {
        val picked = PickedFile("x.pdf", 3, "application/pdf") { ByteArray(3) }
        assertEquals(3, (UploadSource.of(picked).read() as? FileContent.Bytes)?.bytes?.size)
        val gone = PickedFile("gone.pdf", 3, "application/pdf") { error("file removed") }
        assertNull(UploadSource.of(gone).read())
    }
}

internal class UploadViewModelTest : MainDispatcherTest() {
    private val repo = FakeDocumentsRepository().apply {
        world[FolderId("finance")] = LoadState.Content(content(folder("finance", "Finance")))
        world[FolderId("legal")] = LoadState.Content(content(folder("legal", "Legal")))
    }
    private val holder = PickedSourceHolder()
    private val results = NavResults()
    private fun viewModel(scope: CoroutineScope) = UploadViewModel("finance", holder, UploadManager(repo, scope), repo, results)

    @Test
    fun openingWithPickedFilesGoesToReview() = runTest(dispatcher) {
        holder.put(listOf(source("a.pdf"), source("b.pdf")))
        val vm = viewModel(scope())
        advanceUntilIdle()
        assertEquals(UploadPhase.Review, vm.state.value.phase)
        assertEquals(listOf("a.pdf", "b.pdf"), vm.state.value.items.map { it.parts.fullName })
        assertEquals("Finance", vm.state.value.destination.name)
        assertNull(holder.take(), "the hand-over is consumed")
    }

    @Test
    fun openingWithNothingPickedOffersTheSources() = runTest(dispatcher) {
        val vm = viewModel(scope())
        advanceUntilIdle()
        assertEquals(UploadPhase.Choosing, vm.state.value.phase)
        vm.effects.test {
            vm.onAction(UploadAction.PickPhotos)
            assertEquals(UploadEffect.PickSources(photos = true), awaitItem())
        }
    }

    @Test
    fun comingBackWithAScanPicksItUp() = runTest(dispatcher) {
        val vm = viewModel(scope())
        advanceUntilIdle()
        holder.put(listOf(source("Scan 23 Dec 2026.pdf")))
        vm.onAction(UploadAction.CheckHandedOver)
        assertEquals(UploadPhase.Review, vm.state.value.phase)
        assertEquals(1, vm.state.value.items.size)
    }

    @Test
    fun namesAreValidatedAndMustDifferWithinTheBatch() = runTest(dispatcher) {
        holder.put(listOf(source("a.pdf"), source("b.pdf")))
        val vm = viewModel(scope())
        advanceUntilIdle()
        val first = vm.state.value.items[0].key
        vm.onAction(UploadAction.Rename(first, "b"))
        assertEquals(NameError.DUPLICATE, vm.state.value.items[0].error)
        assertTrue(!vm.state.value.canStart)
        vm.onAction(UploadAction.Rename(first, "bad:name"))
        assertEquals(NameError.INVALID_CHARACTERS, vm.state.value.items[0].error)
        vm.onAction(UploadAction.Rename(first, "renamed"))
        assertTrue(vm.state.value.canStart)
        assertEquals("renamed.pdf", vm.state.value.items[0].parts.fullName)
    }

    @Test
    fun aPickedFileWithoutAnExtensionGetsTheOneOfItsType() {
        fun nameOf(name: String, type: String) = ReviewItem.of(1, UploadSource.of(name, ByteArray(1), type)).parts.fullName
        assertEquals("test photo.png", nameOf("test photo", "image/png"))
        assertEquals("data", nameOf("data", "application/octet-stream"))
        assertEquals("photo.jpeg", nameOf("photo.jpeg", "image/jpeg"))
    }

    @Test
    fun removingEveryFileReturnsToTheSourceChoice() = runTest(dispatcher) {
        holder.put(listOf(source("a.pdf")))
        val vm = viewModel(scope())
        advanceUntilIdle()
        vm.onAction(UploadAction.Remove(vm.state.value.items.single().key))
        assertEquals(UploadPhase.Choosing, vm.state.value.phase)
    }

    @Test
    fun theDestinationComesFromTheFolderPickerAnswer() = runTest(dispatcher) {
        holder.put(listOf(source("a.pdf")))
        val vm = viewModel(scope())
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(UploadAction.ChangeDestination)
            val key = (awaitItem() as UploadEffect.Navigate).key as FolderPicker
            results.send(FolderPicked(key.requestId, "legal"))
            advanceUntilIdle()
            assertEquals("Legal", vm.state.value.destination.name)
        }
    }

    @Test
    fun anUploadDestinationWithoutPermissionBlocksStarting() = runTest(dispatcher) {
        repo.destinationCheck = { _, _ -> com.edmsplus.mobile.core.domain.documents.DestinationCheck.NoPermission }
        holder.put(listOf(source("a.pdf")))
        val vm = viewModel(scope())
        advanceUntilIdle()
        assertTrue(!vm.state.value.destination.canUpload)
        vm.onAction(UploadAction.Start)
        assertEquals(UploadPhase.Review, vm.state.value.phase)
    }

    @Test
    fun startingShowsProgressThenASummaryWithFailuresAndRetry() = runTest(dispatcher) {
        var failures = 1
        repo.uploads["fail.pdf"] = {
            if (failures-- > 0) flowOf(UploadState.Progress(0.75f), UploadState.Failed(DataError.Unknown("The server rejected this file")))
            else flowOf(UploadState.Done(file("ok2", "fail.pdf")))
        }
        repo.uploads["ok.pdf"] = { flowOf(UploadState.Done(file("ok", "ok.pdf"))) }
        holder.put(listOf(source("ok.pdf"), source("fail.pdf")))
        val vm = viewModel(scope())
        advanceUntilIdle()
        vm.onAction(UploadAction.Start)
        advanceUntilIdle()

        assertIs<UploadPhase.Progress>(vm.state.value.phase)
        assertEquals(1, vm.state.value.done.size)
        assertEquals(1, vm.state.value.failed.size)
        assertTrue(!vm.state.value.hasActive)

        vm.onAction(UploadAction.RetryFailed)
        advanceUntilIdle()
        assertEquals(2, vm.state.value.done.size)
        assertTrue(vm.state.value.failed.isEmpty())
    }

    @Test
    fun leavingWhileUploadingAsksFirstAndTheUploadsCarryOn() = runTest(dispatcher) {
        val feed = Channel<UploadState>()
        repo.uploads["big.pdf"] = { feed.consumeAsFlow() }
        holder.put(listOf(source("big.pdf")))
        val vm = viewModel(scope())
        advanceUntilIdle()
        vm.onAction(UploadAction.Start)
        advanceUntilIdle()
        assertTrue(vm.state.value.hasActive)

        vm.effects.test {
            vm.onAction(UploadAction.BackPressed)
            assertTrue(vm.state.value.confirmLeave)
            expectNoEvents()

            vm.onAction(UploadAction.StayHere)
            assertTrue(!vm.state.value.confirmLeave)

            vm.onAction(UploadAction.BackPressed)
            vm.onAction(UploadAction.Leave)
            assertEquals(UploadEffect.Close, awaitItem())
        }
        assertTrue(vm.state.value.hasActive, "leaving does not cancel")
    }

    @Test
    fun cancelAllStopsEveryRunningFile() = runTest(dispatcher) {
        val feed = Channel<UploadState>()
        repo.uploads["big.pdf"] = { feed.consumeAsFlow() }
        holder.put(listOf(source("big.pdf")))
        val vm = viewModel(scope())
        advanceUntilIdle()
        vm.onAction(UploadAction.Start)
        advanceUntilIdle()
        vm.onAction(UploadAction.CancelAll)
        advanceUntilIdle()
        assertEquals(JobState.Cancelled, vm.state.value.jobs.single().state)
        assertEquals(1, vm.state.value.cancelled.size)
        assertTrue(vm.state.value.failed.isEmpty(), "cancelling is not a failure")
    }

    @Test
    fun openingAgainShowsTheJobsLeftBehind() = runTest(dispatcher) {
        val feed = Channel<UploadState>()
        repo.uploads["big.pdf"] = { feed.consumeAsFlow() }
        val manager = UploadManager(repo, scope())
        holder.put(listOf(source("big.pdf")))
        val first = UploadViewModel("finance", holder, manager, repo, results)
        advanceUntilIdle()
        first.onAction(UploadAction.Start)
        advanceUntilIdle()
        first.onCleared()
        feed.send(UploadState.Failed(DataError.Offline))
        advanceUntilIdle()

        val again = UploadViewModel(null, holder, manager, repo, results)
        advanceUntilIdle()
        assertIs<UploadPhase.Progress>(again.state.value.phase)
        assertEquals(listOf("big.pdf"), again.state.value.failed.map { it.name })
        assertEquals("Finance", again.state.value.destination.name)
        again.onAction(UploadAction.Finish)
        again.onCleared()
        assertTrue(manager.jobs.value.isEmpty(), "seen failures are done with")
    }

    @Test
    fun newlyPickedFilesAreReviewedRatherThanShowingOldJobs() = runTest(dispatcher) {
        val manager = UploadManager(repo, scope())
        manager.enqueue(listOf(source("old.pdf")), FolderId.Root)
        holder.put(listOf(source("new.pdf")))
        val vm = UploadViewModel(null, holder, manager, repo, results)
        advanceUntilIdle()
        assertEquals(UploadPhase.Review, vm.state.value.phase)
    }

    @Test
    fun progressIsNeverShownWithoutItsJobs() = runTest(dispatcher) {
        // An immediate main dispatcher, as on a device: collectors run inside the call that changes the jobs.
        val immediate = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(immediate)
        val feed = Channel<UploadState>()
        repo.uploads["big.pdf"] = { feed.consumeAsFlow() }
        val manager = UploadManager(repo, CoroutineScope(SupervisorJob() + immediate))
        holder.put(listOf(source("big.pdf")))
        val vm = UploadViewModel("finance", holder, manager, repo, results)
        val seen = mutableListOf<UploadUiState>()
        backgroundScope.launch(immediate) { vm.state.collect { seen += it } }

        vm.onAction(UploadAction.Start)
        assertTrue(seen.none { it.phase is UploadPhase.Progress && it.jobs.isEmpty() })
        assertTrue(vm.state.value.hasActive)

        vm.onAction(UploadAction.Finish)
        vm.onCleared()
        assertEquals(JobState.Running(0f), manager.jobs.value.single().state, "leaving never cancels")
    }

    @Test
    fun theLeaveDialogClosesWhenNothingIsRunningAnyMore() = runTest(dispatcher) {
        val feed = Channel<UploadState>()
        repo.uploads["big.pdf"] = { feed.consumeAsFlow() }
        holder.put(listOf(source("big.pdf")))
        val vm = viewModel(scope())
        advanceUntilIdle()
        vm.onAction(UploadAction.Start)
        advanceUntilIdle()
        vm.onAction(UploadAction.BackPressed)
        assertTrue(vm.state.value.confirmLeave)
        feed.send(UploadState.Failed(DataError.Offline))
        advanceUntilIdle()
        assertTrue(!vm.state.value.confirmLeave)
    }

    @Test
    fun aFailureNotYetSeenSurvivesLeaving() = runTest(dispatcher) {
        val feed = Channel<UploadState>()
        repo.uploads["big.pdf"] = { feed.consumeAsFlow() }
        repo.uploads["bad.pdf"] = { flowOf(UploadState.Failed(DataError.Offline)) }
        val manager = UploadManager(repo, scope())
        holder.put(listOf(source("big.pdf"), source("bad.pdf")))
        val vm = UploadViewModel("finance", holder, manager, repo, results)
        advanceUntilIdle()
        vm.onAction(UploadAction.Start)
        advanceUntilIdle()
        vm.onAction(UploadAction.BackPressed)
        vm.onAction(UploadAction.Leave)
        vm.onCleared()
        assertEquals(listOf("big.pdf", "bad.pdf"), manager.jobs.value.map { it.name })
    }

    @Test
    fun theSummaryCountsFilesThatSucceededBeforeView() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        repo.uploads["ok.pdf"] = { flow { gate.await(); emit(UploadState.Done(file("ok", "ok.pdf"))) } }
        repo.uploads["bad.pdf"] = { flow { gate.await(); emit(UploadState.Failed(DataError.Offline)) } }
        val manager = UploadManager(repo, scope())
        holder.put(listOf(source("ok.pdf"), source("bad.pdf")))
        val first = UploadViewModel("finance", holder, manager, repo, results)
        advanceUntilIdle()
        first.onAction(UploadAction.Start)
        advanceUntilIdle()
        first.onAction(UploadAction.Leave)
        first.onCleared()
        gate.complete(Unit)
        advanceUntilIdle()

        val again = UploadViewModel(null, holder, manager, repo, results)
        advanceUntilIdle()
        assertEquals(1, again.state.value.done.size)
        assertEquals(1, again.state.value.failed.size)
    }

    @Test
    fun leavingWithNothingRunningClosesAtOnce() = runTest(dispatcher) {
        holder.put(listOf(source("a.pdf")))
        val vm = viewModel(scope())
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(UploadAction.BackPressed)
            assertEquals(UploadEffect.Close, awaitItem())
        }
    }
}
