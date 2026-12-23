package com.edmsplus.mobile.feature.documents.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.VersionId
import com.edmsplus.mobile.core.domain.documents.DestinationCheck
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.FileActivity
import com.edmsplus.mobile.core.domain.documents.FileDetail
import com.edmsplus.mobile.core.domain.documents.FileVersion
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.domain.documents.ShareInfo
import com.edmsplus.mobile.core.navigation.FolderPicked
import com.edmsplus.mobile.core.navigation.FolderPicker
import com.edmsplus.mobile.core.navigation.FolderPickerPurpose
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.core.navigation.Preview
import com.edmsplus.mobile.core.platform.ClipboardService
import com.edmsplus.mobile.core.platform.SaveResult
import com.edmsplus.mobile.core.platform.ShareResult
import com.edmsplus.mobile.core.platform.Sharer
import com.edmsplus.mobile.feature.documents.browse.NameField
import com.edmsplus.mobile.feature.documents.support.DeleteNotice
import com.edmsplus.mobile.feature.documents.support.DeleteNotices
import com.edmsplus.mobile.feature.documents.support.TransferOutcome
import com.edmsplus.mobile.feature.documents.support.folderKey
import com.edmsplus.mobile.feature.documents.support.transferItems
import com.edmsplus.mobile.feature.documents.support.validateName
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DetailTab { Details, Versions, Activity }

sealed interface DetailDialog {
    data object Rename : DetailDialog
    data object Delete : DetailDialog
    data class Blocked(val names: List<String>, val destination: String) : DetailDialog
    data class Share(val info: LoadState<ShareInfo>) : DetailDialog
}

data class DetailUiState(
    val file: LoadState<FileDetail> = LoadState.Loading,
    val tab: DetailTab = DetailTab.Details,
    val versions: LoadState<List<FileVersion>> = LoadState.Loading,
    val activity: LoadState<List<FileActivity>> = LoadState.Loading,
    val dialog: DetailDialog? = null,
    val nameField: NameField = NameField(),
    /** A download, share or delete is running; further taps are ignored. */
    val busy: Boolean = false,
)

sealed interface DetailAction {
    data object Retry : DetailAction
    data class SelectTab(val tab: DetailTab) : DetailAction
    data object Open : DetailAction
    data class OpenVersion(val id: VersionId) : DetailAction
    data class OpenFolder(val id: FolderId) : DetailAction
    data object OpenShare : DetailAction
    data object ShareCopy : DetailAction
    data object CopyLink : DetailAction
    data object Download : DetailAction
    data object OpenRename : DetailAction
    data class NameChanged(val text: String) : DetailAction
    data object SubmitName : DetailAction
    data object StartMove : DetailAction
    data object StartCopy : DetailAction
    data object ConfirmDelete : DetailAction
    data object Delete : DetailAction
    data object Dismiss : DetailAction
}

sealed interface DetailMessage {
    data class Downloaded(val fileName: String) : DetailMessage
    data object LinkCopied : DetailMessage
    data object NoAppToShare : DetailMessage
    data object ShareFailed : DetailMessage
    data object DownloadFailed : DetailMessage
    data class Renamed(val name: String) : DetailMessage
    data class Moved(val destination: String) : DetailMessage
    data class Copied(val destination: String) : DetailMessage
    data class Refused(val reason: DestinationCheck) : DetailMessage
    data class Failed(val error: DataError) : DetailMessage
}

sealed interface DetailEffect {
    data class Navigate(val key: NavKey) : DetailEffect
    data class Message(val message: DetailMessage) : DetailEffect
    data object Close : DetailEffect
}

@OptIn(ExperimentalUuidApi::class, ExperimentalCoroutinesApi::class)
class FileDetailViewModel(
    fileId: String,
    private val repository: DocumentsRepository,
    private val sharer: Sharer,
    private val clipboard: ClipboardService,
    private val results: NavResults,
    private val deleteNotices: DeleteNotices,
) : ViewModel() {
    private val id = FileId(fileId)
    private val _state = MutableStateFlow(DetailUiState())
    val state: StateFlow<DetailUiState> = _state.asStateFlow()
    private val _effects = Channel<DetailEffect>(Channel.BUFFERED)
    val effects: Flow<DetailEffect> = _effects.receiveAsFlow()

    private val retries = MutableStateFlow(0)
    private var pendingRequest: Pair<String, FolderPickerPurpose>? = null

    init {
        observe({ repository.file(id) }) { s, v -> s.copy(file = v) }
        observe({ repository.versions(id) }) { s, v -> s.copy(versions = v) }
        observe({ repository.activity(id) }) { s, v -> s.copy(activity = v) }
        viewModelScope.launch { results.of<FolderPicked>().collect { onFolderPicked(it) } }
    }

    private fun <T> observe(source: () -> Flow<LoadState<T>>, apply: (DetailUiState, LoadState<T>) -> DetailUiState) {
        viewModelScope.launch {
            retries.flatMapLatest { source() }.collect { loaded ->
                _state.update { s -> apply(s, loaded) }
            }
        }
    }

    private val current: FileDetail? get() = (_state.value.file as? LoadState.Content)?.value

    fun onAction(action: DetailAction) {
        when (action) {
            DetailAction.Retry -> retries.update { it + 1 }
            is DetailAction.SelectTab -> _state.update { it.copy(tab = action.tab) }
            DetailAction.Open -> send(DetailEffect.Navigate(Preview(id.value)))
            is DetailAction.OpenVersion -> send(DetailEffect.Navigate(Preview(id.value, action.id.value)))
            is DetailAction.OpenFolder -> send(DetailEffect.Navigate(folderKey(action.id)))
            DetailAction.OpenShare -> openShare()
            DetailAction.ShareCopy -> shareCopy()
            DetailAction.CopyLink -> copyLink()
            DetailAction.Download -> download()
            DetailAction.OpenRename -> current?.takeIf { it.file.permissions.canEdit }?.let { c ->
                _state.update { it.copy(dialog = DetailDialog.Rename, nameField = NameField(text = c.file.name)) }
            }
            is DetailAction.NameChanged -> _state.update { it.copy(nameField = NameField(text = action.text, error = validateName(action.text, emptyList()))) }
            DetailAction.SubmitName -> submitName()
            DetailAction.StartMove -> startPicker(FolderPickerPurpose.Move)
            DetailAction.StartCopy -> startPicker(FolderPickerPurpose.Copy)
            DetailAction.ConfirmDelete -> if (current?.file?.permissions?.canDelete == true) _state.update { it.copy(dialog = DetailDialog.Delete) }
            DetailAction.Delete -> delete()
            DetailAction.Dismiss -> _state.update { it.copy(dialog = null, nameField = NameField()) }
        }
    }

    private fun openShare() {
        if (current?.file?.permissions?.canShare != true) return
        _state.update { it.copy(dialog = DetailDialog.Share(LoadState.Loading)) }
        viewModelScope.launch {
            val loaded: LoadState<ShareInfo> = when (val r = repository.shareInfo(id)) {
                is DataResult.Success -> LoadState.Content(r.value)
                is DataResult.Failure -> LoadState.Failed(r.error)
            }
            _state.update { if (it.dialog is DetailDialog.Share) it.copy(dialog = DetailDialog.Share(loaded)) else it }
        }
    }

    private fun shareCopy() {
        val file = current?.file ?: return
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            when (val content = repository.content(id)) {
                is DataResult.Success -> {
                    val result = sharer.shareFile(content.value.bytes, file.name, content.value.mimeType)
                    when (result) {
                        ShareResult.Launched -> _state.update { it.copy(dialog = null) }
                        ShareResult.NoAppAvailable -> send(DetailEffect.Message(DetailMessage.NoAppToShare))
                        is ShareResult.Failed -> send(DetailEffect.Message(DetailMessage.ShareFailed))
                    }
                }
                is DataResult.Failure -> send(DetailEffect.Message(DetailMessage.Failed(content.error)))
            }
            _state.update { it.copy(busy = false) }
        }
    }

    private fun copyLink() {
        val info = ((_state.value.dialog as? DetailDialog.Share)?.info as? LoadState.Content)?.value ?: return
        val link = info.link ?: return
        clipboard.copy(link, label = current?.file?.name.orEmpty())
        _state.update { it.copy(dialog = null) }
        // Android 13 and later show their own confirmation.
        if (!clipboard.showsSystemConfirmation) send(DetailEffect.Message(DetailMessage.LinkCopied))
    }

    private fun download() {
        val file = current?.file ?: return
        if (_state.value.busy || !file.permissions.canDownload) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val message = when (val content = repository.content(id)) {
                is DataResult.Success -> when (val saved = sharer.saveToDownloads(content.value.bytes, file.name, content.value.mimeType)) {
                    is SaveResult.Saved -> DetailMessage.Downloaded(saved.fileName)
                    is SaveResult.Failed -> DetailMessage.DownloadFailed
                }
                is DataResult.Failure -> DetailMessage.Failed(content.error)
            }
            send(DetailEffect.Message(message))
            _state.update { it.copy(busy = false) }
        }
    }

    private fun submitName() {
        val file = current?.file ?: return
        val field = _state.value.nameField
        if (field.submitting) return
        val error = validateName(field.text, emptyList())
        if (error != null) {
            _state.update { it.copy(nameField = field.copy(error = error)) }
            return
        }
        _state.update { it.copy(nameField = field.copy(submitting = true)) }
        viewModelScope.launch {
            val name = field.text.trim()
            when (val r = repository.rename(ItemRef.File(file.id), name)) {
                is DataResult.Success -> {
                    _state.update { it.copy(dialog = null, nameField = NameField()) }
                    send(DetailEffect.Message(DetailMessage.Renamed(name)))
                }
                is DataResult.Failure -> {
                    val fieldError = (r.error as? DataError.Validation)?.fields?.get("name")
                    _state.update { it.copy(nameField = it.nameField.copy(submitting = false, serverError = fieldError)) }
                    if (fieldError == null) send(DetailEffect.Message(DetailMessage.Failed(r.error)))
                }
            }
        }
    }

    private fun startPicker(purpose: FolderPickerPurpose) {
        val file = current?.file ?: return
        val requestId = Uuid.random().toString()
        pendingRequest = requestId to purpose
        send(DetailEffect.Navigate(FolderPicker(requestId, purpose, excludeItemId = file.id.value)))
    }

    private suspend fun onFolderPicked(picked: FolderPicked) {
        val (requestId, purpose) = pendingRequest ?: return
        if (requestId != picked.requestId) return
        pendingRequest = null
        val file = current?.file ?: return
        val destination = picked.folderId?.let(::FolderId) ?: FolderId.Root
        when (val outcome = transferItems(repository, listOf(ItemRef.File(file.id)), listOf(file.name), purpose, destination)) {
            is TransferOutcome.Refused -> send(DetailEffect.Message(DetailMessage.Refused(outcome.reason)))
            is TransferOutcome.Failed -> send(DetailEffect.Message(DetailMessage.Failed(outcome.error)))
            is TransferOutcome.Blocked -> _state.update { it.copy(dialog = DetailDialog.Blocked(outcome.names, outcome.destinationName)) }
            is TransferOutcome.Done -> send(
                DetailEffect.Message(if (purpose == FolderPickerPurpose.Move) DetailMessage.Moved(outcome.destinationName) else DetailMessage.Copied(outcome.destinationName)),
            )
        }
    }

    private fun delete() {
        val file = current?.file ?: return
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, dialog = null) }
        viewModelScope.launch {
            when (val r = repository.delete(listOf(ItemRef.File(file.id)))) {
                is DataResult.Success -> {
                    // This screen is about to go, so the folder underneath shows the Undo.
                    deleteNotices.post(DeleteNotice(listOf(ItemRef.File(file.id)), 1, file.name))
                    send(DetailEffect.Close)
                }
                is DataResult.Failure -> send(DetailEffect.Message(DetailMessage.Failed(r.error)))
            }
            _state.update { it.copy(busy = false) }
        }
    }

    private fun send(effect: DetailEffect) {
        _effects.trySend(effect)
    }
}
