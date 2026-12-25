package com.edmsplus.mobile.feature.documents.upload

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.DestinationCheck
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.FileNameParts
import com.edmsplus.mobile.core.domain.documents.NameError
import com.edmsplus.mobile.core.navigation.FolderPicked
import com.edmsplus.mobile.core.navigation.FolderPicker
import com.edmsplus.mobile.core.navigation.FolderPickerPurpose
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.core.navigation.ScanDocument
import com.edmsplus.mobile.core.platform.FileNames
import com.edmsplus.mobile.feature.documents.support.JobState
import com.edmsplus.mobile.feature.documents.support.PickedSourceHolder
import com.edmsplus.mobile.feature.documents.support.UploadJob
import com.edmsplus.mobile.feature.documents.support.UploadManager
import com.edmsplus.mobile.feature.documents.support.UploadSource
import com.edmsplus.mobile.feature.documents.support.toFolderId
import com.edmsplus.mobile.feature.documents.support.toKeyArg
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [name] is what the user may change; the [extension] stays with the file. */
data class ReviewItem(val key: Int, val source: UploadSource, val name: String, val extension: String, val error: NameError? = null) {
    val parts: FileNameParts get() = FileNameParts(name, extension)

    companion object {
        /** A picked file without an extension gets the one of its type, so it can still be opened later. */
        fun of(key: Int, source: UploadSource): ReviewItem {
            val parts = FileNameParts.of(source.name)
            val extension = parts.extension.ifEmpty { FileNames.extensionForMimeType(source.mimeType).orEmpty() }
            return ReviewItem(key, source, parts.base, extension)
        }
    }
}

data class Destination(val id: FolderId, val name: String?, val canUpload: Boolean)

/** What the screen is for right now. A batch moves from [Choosing] or [Review] to [Progress] and never back. */
sealed interface UploadPhase {
    /** Opened with nothing picked (from Home): offer the sources first. */
    data object Choosing : UploadPhase
    data object Review : UploadPhase
    data class Progress(val jobIds: List<Long>) : UploadPhase
}

data class UploadUiState(
    val phase: UploadPhase = UploadPhase.Choosing,
    val destination: Destination = Destination(FolderId.Root, null, canUpload = true),
    val items: List<ReviewItem> = emptyList(),
    val jobs: List<UploadJob> = emptyList(),
    val confirmLeave: Boolean = false,
) {
    val hasActive: Boolean get() = jobs.any { it.state.isActive }
    val done: List<UploadJob> get() = jobs.filter { it.state is JobState.Done }
    val failed: List<UploadJob> get() = jobs.filter { it.state is JobState.Failed }
    val cancelled: List<UploadJob> get() = jobs.filter { it.state is JobState.Cancelled }
    val canStart: Boolean get() = items.isNotEmpty() && items.all { it.error == null } && destination.canUpload
}

sealed interface UploadAction {
    /** The screen came back to the front; a scan or picker may have left files in the holder. */
    data object CheckHandedOver : UploadAction
    data object PickFiles : UploadAction
    data object PickPhotos : UploadAction
    data object Scan : UploadAction
    data class Rename(val key: Int, val text: String) : UploadAction
    data class Remove(val key: Int) : UploadAction
    data object ChangeDestination : UploadAction
    data object Start : UploadAction
    data class Cancel(val jobId: Long) : UploadAction
    data object CancelAll : UploadAction
    data class Retry(val jobId: Long) : UploadAction
    data object RetryFailed : UploadAction
    data object BackPressed : UploadAction
    data object StayHere : UploadAction
    data object Leave : UploadAction
    data object Finish : UploadAction
}

sealed interface UploadEffect {
    data class Navigate(val key: NavKey) : UploadEffect
    data class PickSources(val photos: Boolean) : UploadEffect
    data object Close : UploadEffect
}

/**
 * Review, upload and summary for one batch. The uploads themselves live in [UploadManager], so leaving
 * this screen does not stop them.
 */
@OptIn(ExperimentalUuidApi::class)
class UploadViewModel(
    destinationFolderId: String?,
    private val holder: PickedSourceHolder,
    private val manager: UploadManager,
    private val repository: DocumentsRepository,
    private val results: NavResults,
) : ViewModel() {
    private val _state = MutableStateFlow(UploadUiState(destination = Destination(destinationFolderId.toFolderId(), null, true)))
    val state: StateFlow<UploadUiState> = _state.asStateFlow()
    private val _effects = Channel<UploadEffect>(Channel.BUFFERED)
    val effects: Flow<UploadEffect> = _effects.receiveAsFlow()

    private var nextKey = 0
    private var pickerRequest: String? = null

    init {
        takeHandedOver()
        if (_state.value.phase == UploadPhase.Choosing) showEarlierJobs()
        loadDestination(_state.value.destination.id)
        viewModelScope.launch {
            results.of<FolderPicked>().collect { picked ->
                if (picked.requestId == pickerRequest) {
                    pickerRequest = null
                    loadDestination(picked.folderId.toFolderId())
                }
            }
        }
        viewModelScope.launch {
            manager.jobs.collect { all ->
                _state.update { s ->
                    val phase = s.phase as? UploadPhase.Progress ?: return@update s
                    val jobs = phase.jobIds.mapNotNull { id -> all.firstOrNull { it.id == id } }
                    // Nothing left running, so there is nothing to ask about.
                    s.copy(jobs = jobs, confirmLeave = s.confirmLeave && jobs.any { it.state.isActive })
                }
            }
        }
    }

    fun onAction(action: UploadAction) {
        when (action) {
            UploadAction.CheckHandedOver -> if (_state.value.phase !is UploadPhase.Progress) takeHandedOver()
            UploadAction.PickFiles -> _effects.trySend(UploadEffect.PickSources(photos = false))
            UploadAction.PickPhotos -> _effects.trySend(UploadEffect.PickSources(photos = true))
            UploadAction.Scan -> _effects.trySend(UploadEffect.Navigate(ScanDocument(_state.value.destination.id.toKeyArg())))
            is UploadAction.Rename -> rename(action.key, action.text)
            is UploadAction.Remove -> remove(action.key)
            UploadAction.ChangeDestination -> changeDestination()
            UploadAction.Start -> start()
            is UploadAction.Cancel -> manager.cancel(action.jobId)
            UploadAction.CancelAll -> (_state.value.phase as? UploadPhase.Progress)?.let { manager.cancelAll(it.jobIds) }
            is UploadAction.Retry -> manager.retry(action.jobId)
            UploadAction.RetryFailed -> _state.value.failed.forEach { manager.retry(it.id) }
            UploadAction.BackPressed -> if (_state.value.hasActive) _state.update { it.copy(confirmLeave = true) } else finish()
            UploadAction.StayHere -> _state.update { it.copy(confirmLeave = false) }
            UploadAction.Leave -> _effects.trySend(UploadEffect.Close)
            UploadAction.Finish -> finish()
        }
    }

    private fun takeHandedOver() {
        val sources = holder.take() ?: return
        _state.update { s ->
            val added = sources.map { ReviewItem.of(nextKey++, it) }
            val all = (s.items + added).let(::revalidate)
            s.copy(items = all, phase = UploadPhase.Review)
        }
    }

    /** Nothing new to upload: show what is still running, or failed out of sight. */
    private fun showEarlierJobs() {
        val jobs = manager.jobs.value
        if (jobs.isEmpty()) return
        manager.watch(jobs.map { it.id })
        _state.update {
            it.copy(phase = UploadPhase.Progress(jobs.map { job -> job.id }), jobs = jobs, destination = Destination(jobs.first().destination, null, true))
        }
    }

    private fun rename(key: Int, text: String) = _state.update { s ->
        s.copy(items = revalidate(s.items.map { if (it.key == key) it.copy(name = text) else it }))
    }

    private fun remove(key: Int) = _state.update { s ->
        val left = revalidate(s.items.filterNot { it.key == key })
        s.copy(items = left, phase = if (left.isEmpty()) UploadPhase.Choosing else s.phase)
    }

    /** A name must be valid and different from the others in this batch. The server renames clashes with existing files. */
    private fun revalidate(items: List<ReviewItem>): List<ReviewItem> = items.map { item ->
        val others = items.filter { it.key != item.key }.map { it.parts.fullName }
        item.copy(error = item.parts.validate(others))
    }

    private fun changeDestination() {
        val requestId = Uuid.random().toString()
        pickerRequest = requestId
        _effects.trySend(
            UploadEffect.Navigate(
                FolderPicker(requestId, FolderPickerPurpose.UploadDestination),
            ),
        )
    }

    private fun loadDestination(id: FolderId) {
        _state.update { it.copy(destination = Destination(id, null, canUpload = true)) }
        viewModelScope.launch {
            val loaded = repository.folder(id).first { it !is LoadState.Loading }
            val check = repository.checkDestination(emptyList(), id)
            val name = (loaded as? LoadState.Content)?.value?.folder?.name
            _state.update { if (it.destination.id == id) it.copy(destination = Destination(id, name, check == DestinationCheck.Allowed)) else it }
        }
    }

    private fun start() {
        val s = _state.value
        if (s.phase != UploadPhase.Review || !s.canStart) return
        val sources = s.items.map { item ->
            UploadSource(item.parts.fullName, item.source.sizeBytes, item.source.mimeType) { item.source.read() }
        }
        val ids = manager.enqueue(sources, s.destination.id)
        // Phase and jobs change together: a Progress phase with no jobs would read as "all done".
        _state.update { it.copy(phase = UploadPhase.Progress(ids), jobs = manager.jobs.value.filter { job -> job.id in ids }, items = emptyList()) }
    }

    private fun finish() {
        // Done or Back with the results on screen: the user has seen them. Anything still running carries on.
        (_state.value.phase as? UploadPhase.Progress)?.let { manager.acknowledge(it.jobIds) }
        _effects.trySend(UploadEffect.Close)
    }

    public override fun onCleared() {
        (_state.value.phase as? UploadPhase.Progress)?.let { manager.release(it.jobIds) }
    }
}
