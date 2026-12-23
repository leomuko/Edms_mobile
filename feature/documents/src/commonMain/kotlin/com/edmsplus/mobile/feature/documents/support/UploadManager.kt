package com.edmsplus.mobile.feature.documents.support

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.UploadItem
import com.edmsplus.mobile.core.domain.documents.UploadState
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.core.domain.session.SessionOwner
import com.edmsplus.mobile.core.ui.sizeOr
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

sealed interface JobState {
    data class Running(val fraction: Float) : JobState
    data class Done(val file: FileItem) : JobState
    data class Failed(val error: DataError) : JobState
    data object Cancelled : JobState

    val isActive: Boolean get() = this is Running
}

data class UploadJob(
    val id: Long,
    val name: String,
    val sizeBytes: Long,
    val destination: FolderId,
    val state: JobState,
)

/**
 * Runs uploads in an application-lifetime [scope], so they carry on when the user leaves the Upload screen.
 * Each file is its own job, which can be cancelled and retried on its own.
 *
 * Threading: all state here is confined to the main thread. [scope] must dispatch on main and every
 * function is called from main. Reading a file and uploading it suspend and do their own IO.
 *
 * A job the screen is showing is "watched". Failures stay until the user has seen or dismissed them.
 * Successes finished out of sight are dropped once no unwatched job is running or failed; until then
 * they are kept, so that the summary can count them.
 *
 * [onCutShort] tells the user that changing workspace stopped a running upload.
 */
class UploadManager(
    private val repository: DocumentsRepository,
    private val scope: CoroutineScope,
    private val onCutShort: () -> Unit = {},
) : SessionBound {
    private val _jobs = MutableStateFlow<List<UploadJob>>(emptyList())
    val jobs: StateFlow<List<UploadJob>> = _jobs.asStateFlow()

    private val sources = mutableMapOf<Long, UploadSource>()
    /** The current attempt of each job still in flight. Updates from any other attempt are ignored. */
    private val running = mutableMapOf<Long, Job>()
    private val watched = mutableSetOf<Long>()
    private var nextId = 1L

    /** Files being read and sent at the same time; the rest wait. Keeps memory and the connection in hand. */
    private val slots = Semaphore(MAX_PARALLEL)

    /** Queues every file and returns the job ids in the same order. The jobs start out watched. */
    fun enqueue(items: List<UploadSource>, destination: FolderId): List<Long> = items.map { source ->
        val id = nextId++
        sources[id] = source
        watched += id
        _jobs.update { it + UploadJob(id, source.name, source.sizeBytes, destination, JobState.Running(0f)) }
        start(id)
        id
    }

    /** A screen is showing these jobs. */
    fun watch(ids: Collection<Long>) {
        watched += ids
    }

    /** The screen showing these jobs has gone. Running and failed ones are still to be reported. */
    fun release(ids: Collection<Long>) {
        watched -= ids.toSet()
        forget(_jobs.value.filter { it.id in ids && it.state == JobState.Cancelled }.map { it.id })
        prune()
    }

    /** The user has seen how these jobs ended. The ones still running are left to finish unwatched. */
    fun acknowledge(ids: Collection<Long>) {
        watched -= ids.toSet()
        forget(ids.filter { !isActive(it) })
        prune()
    }

    fun cancel(id: Long) {
        if (!isActive(id)) return
        running.remove(id)?.cancel()
        setState(id, JobState.Cancelled)
    }

    fun cancelAll(ids: Collection<Long>) = ids.forEach(::cancel)

    fun retry(id: Long) {
        val job = _jobs.value.firstOrNull { it.id == id } ?: return
        if (job.state.isActive) return
        setState(id, JobState.Running(0f))
        start(id)
    }

    /** Drops jobs for good, stopping any that still run. */
    fun forget(ids: Collection<Long>) {
        ids.forEach { running.remove(it)?.cancel() }
        drop(ids.toSet())
    }

    /** One person's files must never upload, or show up, in another's session. */
    override fun onOwnerChanged(from: SessionOwner?, to: SessionOwner?) {
        val cutShort = _jobs.value.any { it.state.isActive }
        forget(_jobs.value.map { it.id })
        if (cutShort && to != null && to.user == from?.user) onCutShort()
    }

    /** Drops every job that is no longer running: the user has dismissed what is left to report. */
    fun dismissFinished() = forget(_jobs.value.filter { !it.state.isActive }.map { it.id })

    private fun isActive(id: Long) = _jobs.value.any { it.id == id && it.state.isActive }

    private fun drop(ids: Set<Long>) {
        ids.forEach { sources.remove(it) }
        watched -= ids
        _jobs.update { list -> list.filterNot { it.id in ids } }
    }

    private fun start(id: Long) {
        running.remove(id)?.cancel()
        // Lazy, so the attempt is on record before its first line runs, even on an immediate dispatcher.
        val attempt = scope.launch(start = CoroutineStart.LAZY) { slots.withPermit { upload(id, coroutineContext.job) } }
        running[id] = attempt
        attempt.invokeOnCompletion { if (running[id] === attempt) running.remove(id) }
        attempt.start()
    }

    private suspend fun upload(id: Long, attempt: Job) {
        val job = _jobs.value.firstOrNull { it.id == id } ?: return
        val source = sources[id] ?: return
        val content = source.read()
        if (content == null) {
            report(id, attempt, JobState.Failed(DataError.Unknown("This file can't be read any more")))
            return
        }
        val item = UploadItem(job.name, content.sizeOr(source.sizeBytes), source.mimeType, content)
        repository.upload(item, job.destination).collect { update ->
            report(
                id,
                attempt,
                when (update) {
                    is UploadState.Progress -> JobState.Running(update.fraction)
                    is UploadState.Done -> JobState.Done(update.file)
                    is UploadState.Failed -> JobState.Failed(update.error)
                },
            )
        }
    }

    /** An update from a cancelled or replaced attempt must not overwrite what happened since. */
    private fun report(id: Long, attempt: Job, state: JobState) {
        if (running[id] !== attempt) return
        setState(id, state)
        prune()
    }

    /** Drops unwatched successes once there is nothing left among the unwatched to report. */
    private fun prune() {
        val unwatched = _jobs.value.filter { it.id !in watched }
        if (unwatched.none { it.state.isActive || it.state is JobState.Failed }) drop(unwatched.map { it.id }.toSet())
    }

    private fun setState(id: Long, state: JobState) {
        _jobs.update { list -> list.map { if (it.id == id) it.copy(state = state) else it } }
    }

    private companion object {
        const val MAX_PARALLEL = 3
    }
}
