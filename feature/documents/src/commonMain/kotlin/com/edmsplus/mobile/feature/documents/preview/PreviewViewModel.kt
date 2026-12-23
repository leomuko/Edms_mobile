package com.edmsplus.mobile.feature.documents.preview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.VersionId
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.documents.FilePreview
import com.edmsplus.mobile.core.platform.PdfDocument
import com.edmsplus.mobile.core.platform.PdfError
import com.edmsplus.mobile.core.platform.PdfOpenResult
import com.edmsplus.mobile.core.platform.PdfRenderer
import com.edmsplus.mobile.core.platform.SaveResult
import com.edmsplus.mobile.core.platform.ShareResult
import com.edmsplus.mobile.core.platform.Sharer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PreviewContent {
    /** The document stays open while the screen shows it; [PreviewViewModel] closes it. */
    class Pdf(val document: PdfDocument) : PreviewContent
    class Image(val bytes: ByteArray) : PreviewContent
    data class Text(val text: String) : PreviewContent
    /** In-app preview is not offered for this kind: the screen offers Open in another app and Download. */
    data class External(val kind: FileKind) : PreviewContent
    data class PdfProblem(val error: PdfError) : PreviewContent
}

data class PreviewUiState(
    val title: String = "",
    val content: LoadState<PreviewContent> = LoadState.Loading,
    val canDownload: Boolean = false,
    val busy: Boolean = false,
)

sealed interface PreviewAction {
    data object Retry : PreviewAction
    data object OpenInOtherApp : PreviewAction
    data object Download : PreviewAction
}

sealed interface PreviewMessage {
    data class Downloaded(val fileName: String) : PreviewMessage
    data object DownloadFailed : PreviewMessage
    data object NoAppToOpen : PreviewMessage
    data object OpenFailed : PreviewMessage
    data class Failed(val error: DataError) : PreviewMessage
}

class PreviewViewModel(
    fileId: String,
    versionId: String?,
    private val repository: DocumentsRepository,
    private val renderer: PdfRenderer,
    private val sharer: Sharer,
) : ViewModel() {
    private val id = FileId(fileId)
    private val version = versionId?.let(::VersionId)
    private val _state = MutableStateFlow(PreviewUiState())
    val state: StateFlow<PreviewUiState> = _state.asStateFlow()
    private val _messages = Channel<PreviewMessage>(Channel.BUFFERED)
    val messages: Flow<PreviewMessage> = _messages.receiveAsFlow()

    private var openDocument: PdfDocument? = null
    private var fileName: String = ""

    init {
        load()
    }

    fun onAction(action: PreviewAction) {
        when (action) {
            PreviewAction.Retry -> load()
            PreviewAction.OpenInOtherApp -> deliver(open = true)
            PreviewAction.Download -> deliver(open = false)
        }
    }

    private fun load() {
        releaseDocument()
        _state.update { it.copy(content = LoadState.Loading) }
        viewModelScope.launch {
            val detail = repository.file(id).first { it !is LoadState.Loading }
            if (detail is LoadState.Failed) {
                _state.update { it.copy(content = LoadState.Failed(detail.error)) }
                return@launch
            }
            val file = (detail as LoadState.Content).value.file
            fileName = file.name
            _state.update { it.copy(title = file.name, canDownload = file.permissions.canDownload) }
            val content: LoadState<PreviewContent> = when (val preview = repository.previewOf(id, version)) {
                is DataResult.Failure -> LoadState.Failed(preview.error)
                is DataResult.Success -> LoadState.Content(toContent(preview.value))
            }
            _state.update { it.copy(content = content) }
        }
    }

    private suspend fun toContent(preview: FilePreview): PreviewContent = when (preview) {
        is FilePreview.Pdf -> when (val opened = renderer.open(preview.content.bytes)) {
            is PdfOpenResult.Opened -> {
                openDocument = opened.document
                PreviewContent.Pdf(opened.document)
            }
            is PdfOpenResult.Failed -> PreviewContent.PdfProblem(opened.error)
        }
        is FilePreview.Image -> PreviewContent.Image(preview.content.bytes)
        is FilePreview.Text -> PreviewContent.Text(preview.text)
        is FilePreview.External -> PreviewContent.External(preview.kind)
    }

    private fun deliver(open: Boolean) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val message = when (val content = repository.content(id, version)) {
                is DataResult.Failure -> PreviewMessage.Failed(content.error)
                is DataResult.Success -> {
                    val bytes = content.value.bytes
                    val mime = content.value.mimeType
                    if (open) {
                        when (sharer.openInOtherApp(bytes, fileName, mime)) {
                            ShareResult.Launched -> null
                            ShareResult.NoAppAvailable -> PreviewMessage.NoAppToOpen
                            is ShareResult.Failed -> PreviewMessage.OpenFailed
                        }
                    } else {
                        when (val saved = sharer.saveToDownloads(bytes, fileName, mime)) {
                            is SaveResult.Saved -> PreviewMessage.Downloaded(saved.fileName)
                            is SaveResult.Failed -> PreviewMessage.DownloadFailed
                        }
                    }
                }
            }
            message?.let { _messages.trySend(it) }
            _state.update { it.copy(busy = false) }
        }
    }

    private fun releaseDocument() {
        openDocument?.close()
        openDocument = null
    }

    /** The PDF is closed when the screen goes, so its pages and file handle are freed. */
    override fun onCleared() = releaseDocument()
}
