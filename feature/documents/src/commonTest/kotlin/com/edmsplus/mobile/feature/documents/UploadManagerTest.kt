@file:OptIn(ExperimentalCoroutinesApi::class)

package com.edmsplus.mobile.feature.documents

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.documents.UploadState
import com.edmsplus.mobile.core.domain.session.SessionOwner
import com.edmsplus.mobile.feature.documents.support.JobState
import com.edmsplus.mobile.feature.documents.support.UploadManager
import com.edmsplus.mobile.feature.documents.support.UploadSource
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

internal class UploadManagerTest {
    private val repo = FakeDocumentsRepository()

    @Test
    fun anUploadReportsProgressAndFinishes() = runTest {
        val done = file("new", "Plan.pdf")
        repo.uploads["Plan.pdf"] = { flowOf(UploadState.Progress(0f), UploadState.Progress(0.5f), UploadState.Done(done)) }
        val manager = UploadManager(repo, scope())
        val ids = manager.enqueue(listOf(source("Plan.pdf")), FolderId("finance"))
        advanceUntilIdle()
        assertEquals(JobState.Done(done), manager.jobs.value.single { it.id == ids.single() }.state)
    }

    @Test
    fun aFileWithFailInItsNameFailsAndKeepsOthersGoing() = runTest {
        repo.uploads["fail-me.pdf"] = { flowOf(UploadState.Progress(0.75f), UploadState.Failed(DataError.Unknown("The server rejected this file"))) }
        val manager = UploadManager(repo, scope())
        val ids = manager.enqueue(listOf(source("fail-me.pdf"), source("fine.pdf")), FolderId.Root)
        advanceUntilIdle()
        assertEquals(JobState.Failed(DataError.Unknown("The server rejected this file")), manager.jobs.value.first { it.id == ids[0] }.state)
        assertIs<JobState.Running>(manager.jobs.value.first { it.id == ids[1] }.state)
    }

    private fun owner(user: Long, workspace: Long) = SessionOwner(UserNo(user), WorkspaceId(workspace))

    @Test
    fun changingWorkspaceStopsUploadsAndSaysSo() = runTest {
        var told = 0
        val manager = UploadManager(repo, scope(), onCutShort = { told++ })
        manager.enqueue(listOf(source("Report.pdf")), FolderId.Root)
        manager.onOwnerChanged(from = owner(1, 1), to = owner(1, 2))
        advanceUntilIdle()
        assertTrue(manager.jobs.value.isEmpty())
        assertEquals(1, told)
    }

    @Test
    fun theNextPersonNeitherSeesNorHearsAboutEarlierUploads() = runTest {
        var told = 0
        val manager = UploadManager(repo, scope(), onCutShort = { told++ })
        manager.enqueue(listOf(source("Report.pdf")), FolderId.Root)
        manager.onOwnerChanged(from = owner(1, 1), to = null)
        manager.onOwnerChanged(from = null, to = owner(2, 1))
        advanceUntilIdle()
        assertTrue(manager.jobs.value.isEmpty())
        assertEquals(0, told)
    }

    @Test
    fun aFailedUploadCanBeRetried() = runTest {
        var attempts = 0
        val done = file("new", "Plan.pdf")
        repo.uploads["Plan.pdf"] = {
            attempts++
            if (attempts == 1) flowOf(UploadState.Failed(DataError.Offline)) else flowOf(UploadState.Done(done))
        }
        val manager = UploadManager(repo, scope())
        val id = manager.enqueue(listOf(source("Plan.pdf")), FolderId.Root).single()
        advanceUntilIdle()
        assertEquals(JobState.Failed(DataError.Offline), manager.jobs.value.single().state)

        manager.retry(id)
        advanceUntilIdle()
        assertEquals(JobState.Done(done), manager.jobs.value.single().state)
        assertEquals(2, attempts)
    }

    @Test
    fun aRunningUploadCanBeCancelledAndThenRetried() = runTest {
        val feed = Channel<UploadState>()
        repo.uploads["Big.pdf"] = { feed.consumeAsFlow() }
        val manager = UploadManager(repo, scope())
        val id = manager.enqueue(listOf(source("Big.pdf")), FolderId.Root).single()
        advanceUntilIdle()
        feed.send(UploadState.Progress(0.4f))
        advanceUntilIdle()
        assertEquals(JobState.Running(0.4f), manager.jobs.value.single().state)

        manager.cancel(id)
        advanceUntilIdle()
        assertEquals(JobState.Cancelled, manager.jobs.value.single().state)

        repo.uploads["Big.pdf"] = { flowOf(UploadState.Progress(0.1f)) }
        manager.retry(id)
        advanceUntilIdle()
        assertEquals(JobState.Running(0.1f), manager.jobs.value.single().state)
    }

    @Test
    fun anUnreadableFileFailsWithoutCallingTheRepository() = runTest {
        val unreadable = UploadSource("gone.pdf", 5, "application/pdf") { null }
        val manager = UploadManager(repo, scope())
        manager.enqueue(listOf(unreadable), FolderId.Root)
        advanceUntilIdle()
        assertIs<JobState.Failed>(manager.jobs.value.single().state)
    }

    @Test
    fun onlyThreeFilesAreReadAtOnceAndTheRestFollow() = runTest {
        val feeds = List(4) { Channel<UploadState>() }
        var read = 0
        val sources = List(4) { i ->
            repo.uploads["$i.pdf"] = { feeds[i].consumeAsFlow() }
            UploadSource("$i.pdf", 1, "application/pdf") { FileContent.Bytes(ByteArray(1), "application/pdf").also { read++ } }
        }
        val manager = UploadManager(repo, scope())
        val ids = manager.enqueue(sources, FolderId.Root)
        advanceUntilIdle()
        assertEquals(3, read)
        manager.cancel(ids.first())
        advanceUntilIdle()
        assertEquals(4, read)
    }

    @Test
    fun uploadsKeepRunningWhenNobodyIsWatching() = runTest {
        // The manager owns the scope, not a screen: a job started here finishes with no collector at all.
        val done = file("new", "Plan.pdf")
        repo.uploads["Plan.pdf"] = { flow { emit(UploadState.Progress(0.5f)); emit(UploadState.Done(done)) } }
        val manager = UploadManager(repo, scope())
        manager.enqueue(listOf(source("Plan.pdf")), FolderId.Root)
        advanceUntilIdle()
        assertIs<JobState.Done>(manager.jobs.value.single().state)
    }

    /** A flow that ignores cancellation and reports once more when told to. */
    private class LateProgress : Flow<UploadState> {
        private var waiting: Continuation<Unit>? = null
        override suspend fun collect(collector: FlowCollector<UploadState>) {
            suspendCoroutine { waiting = it }
            collector.emit(UploadState.Progress(0.9f))
        }
        fun report() = checkNotNull(waiting).resume(Unit)
    }

    @Test
    fun cancelWinsOverALateProgressUpdate() = runTest {
        val late = LateProgress()
        repo.uploads["Big.pdf"] = { late }
        val manager = UploadManager(repo, scope())
        val id = manager.enqueue(listOf(source("Big.pdf")), FolderId.Root).single()
        advanceUntilIdle()
        manager.cancel(id)
        late.report()
        advanceUntilIdle()
        assertEquals(JobState.Cancelled, manager.jobs.value.single().state)
    }

    @Test
    fun aRetryIsNotDisturbedByTheAttemptItReplaced() = runTest {
        val late = LateProgress()
        val feed = Channel<UploadState>()
        var attempts = 0
        repo.uploads["Big.pdf"] = { if (attempts++ == 0) late else feed.consumeAsFlow() }
        val manager = UploadManager(repo, scope())
        val id = manager.enqueue(listOf(source("Big.pdf")), FolderId.Root).single()
        advanceUntilIdle()
        manager.cancel(id)
        manager.retry(id)
        advanceUntilIdle()
        feed.send(UploadState.Progress(0.2f))
        advanceUntilIdle()
        late.report()
        advanceUntilIdle()
        assertEquals(JobState.Running(0.2f), manager.jobs.value.single().state)
    }

    @Test
    fun offScreenSuccessesAreDroppedAndFailuresKeptUntilDismissed() = runTest {
        val gate = CompletableDeferred<Unit>()
        repo.uploads["ok.pdf"] = { flow { gate.await(); emit(UploadState.Done(file("ok", "ok.pdf"))) } }
        repo.uploads["bad.pdf"] = { flow { gate.await(); emit(UploadState.Failed(DataError.Offline)) } }
        val manager = UploadManager(repo, scope())
        val ids = manager.enqueue(listOf(source("ok.pdf"), source("bad.pdf")), FolderId.Root)
        advanceUntilIdle()
        manager.release(ids)
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("ok.pdf", "bad.pdf"), manager.jobs.value.map { it.name }, "the success is kept to be counted")
        manager.dismissFinished()
        assertTrue(manager.jobs.value.isEmpty())
    }

    @Test
    fun aBatchThatFullySucceedsOffScreenIsDropped() = runTest {
        val gate = CompletableDeferred<Unit>()
        repo.uploads["a.pdf"] = { flow { gate.await(); emit(UploadState.Done(file("a", "a.pdf"))) } }
        val manager = UploadManager(repo, scope())
        manager.release(manager.enqueue(listOf(source("a.pdf")), FolderId.Root))
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(manager.jobs.value.isEmpty())
    }

    @Test
    fun forgottenJobsLeaveTheList() = runTest {
        val manager = UploadManager(repo, scope())
        val ids = manager.enqueue(listOf(source("a.pdf"), source("b.pdf")), FolderId.Root)
        advanceUntilIdle()
        manager.forget(listOf(ids[0]))
        assertEquals(listOf(ids[1]), manager.jobs.value.map { it.id })
    }
}
