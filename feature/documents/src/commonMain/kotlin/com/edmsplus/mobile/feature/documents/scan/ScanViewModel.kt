package com.edmsplus.mobile.feature.documents.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.domain.documents.FileNameParts
import com.edmsplus.mobile.core.domain.documents.NameError
import com.edmsplus.mobile.core.platform.ImagesToPdf
import com.edmsplus.mobile.core.platform.PdfBuildResult
import com.edmsplus.mobile.core.platform.ScanResult
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.feature.documents.support.PickedSourceHolder
import com.edmsplus.mobile.feature.documents.support.UploadSource
import kotlin.time.Clock
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One scanned page. Identity equality is enough: pages are never compared by their bytes. */
class ScanPage(val id: Int, val jpeg: ByteArray)

sealed interface ScanPhase {
    /** The scanner is open or about to open. */
    data object Scanning : ScanPhase
    data class Unavailable(val reason: String?) : ScanPhase
    data object Review : ScanPhase
}

enum class ScanProblem { NoPages, UnreadablePage, CannotBuild }

data class ScanUiState(
    val phase: ScanPhase = ScanPhase.Scanning,
    val pages: List<ScanPage> = emptyList(),
    val name: String = "",
    val nameError: NameError? = null,
    val building: Boolean = false,
    val problem: ScanProblem? = null,
) {
    val canUpload: Boolean get() = pages.isNotEmpty() && nameError == null && name.isNotBlank() && !building
    val canAddPage: Boolean get() = pages.size < MAX_PAGES
}

const val MAX_PAGES = 20

sealed interface ScanAction {
    data class ScanFinished(val result: ScanResult) : ScanAction
    /** Photos read by the Route; unreadable ones were left out. */
    data class PhotosPicked(val pages: List<ByteArray>) : ScanAction
    data object ChoosePhotos : ScanAction
    data object AddPage : ScanAction
    data class Move(val id: Int, val delta: Int) : ScanAction
    data class Delete(val id: Int) : ScanAction
    data class NameChanged(val text: String) : ScanAction
    data object Upload : ScanAction
    data object Cancel : ScanAction
}

sealed interface ScanEffect {
    data class RequestScan(val maxPages: Int) : ScanEffect
    data object PickPhotos : ScanEffect
    /** The pages are in the holder: the Route goes back, then opens Upload. */
    data object OpenUpload : ScanEffect
    data object Close : ScanEffect
}

class ScanViewModel(
    clock: Clock,
    private val imagesToPdf: ImagesToPdf,
    private val holder: PickedSourceHolder,
) : ViewModel() {
    private val _state = MutableStateFlow(ScanUiState(name = defaultName(clock)))
    val state: StateFlow<ScanUiState> = _state.asStateFlow()
    private val _effects = Channel<ScanEffect>(Channel.BUFFERED)
    val effects: Flow<ScanEffect> = _effects.receiveAsFlow()

    private var nextId = 0
    /** The scanner's own PDF, usable only while the pages are exactly what it returned. */
    private var scannerPdf: ByteArray? = null

    init {
        _effects.trySend(ScanEffect.RequestScan(MAX_PAGES))
    }

    fun onAction(action: ScanAction) {
        when (action) {
            is ScanAction.ScanFinished -> onScanFinished(action.result)
            is ScanAction.PhotosPicked -> addPages(action.pages, fromScanner = false)
            ScanAction.ChoosePhotos -> _effects.trySend(ScanEffect.PickPhotos)
            ScanAction.AddPage -> if (_state.value.canAddPage) _effects.trySend(ScanEffect.RequestScan(MAX_PAGES - _state.value.pages.size))
            is ScanAction.Move -> move(action.id, action.delta)
            is ScanAction.Delete -> edit { it.filterNot { page -> page.id == action.id } }
            is ScanAction.NameChanged -> _state.update { it.copy(name = action.text, nameError = FileNameParts(action.text, PDF).validate(emptyList()), problem = null) }
            ScanAction.Upload -> upload()
            ScanAction.Cancel -> _effects.trySend(ScanEffect.Close)
        }
    }

    private fun onScanFinished(result: ScanResult) {
        when (result) {
            is ScanResult.Scanned -> {
                val first = _state.value.pages.isEmpty()
                addPages(result.document.pages, fromScanner = true)
                if (first) scannerPdf = result.document.pdf
            }
            ScanResult.Cancelled -> if (_state.value.pages.isEmpty()) _effects.trySend(ScanEffect.Close)
            is ScanResult.Unavailable -> if (_state.value.pages.isEmpty()) _state.update { it.copy(phase = ScanPhase.Unavailable(result.reason)) }
        }
    }

    private fun addPages(bytes: List<ByteArray>, fromScanner: Boolean) {
        if (bytes.isEmpty()) return
        // Adding to a scan means the scanner's PDF no longer matches.
        if (_state.value.pages.isNotEmpty()) scannerPdf = null
        _state.update { s ->
            val added = bytes.take(MAX_PAGES - s.pages.size).map { ScanPage(nextId++, it) }
            s.copy(phase = ScanPhase.Review, pages = s.pages + added, problem = null)
        }
    }

    private fun move(id: Int, delta: Int) = edit { pages ->
        val from = pages.indexOfFirst { it.id == id }
        val to = from + delta
        if (from < 0 || to !in pages.indices) pages else pages.toMutableList().apply { add(to, removeAt(from)) }
    }

    private fun edit(change: (List<ScanPage>) -> List<ScanPage>) {
        scannerPdf = null
        _state.update { it.copy(pages = change(it.pages), problem = null) }
    }

    private fun upload() {
        val s = _state.value
        if (!s.canUpload) return
        _state.update { it.copy(building = true, problem = null) }
        viewModelScope.launch {
            val fileName = FileNameParts(s.name, PDF).fullName
            val pdf = when (val built = imagesToPdf.build(s.pages.map { it.jpeg })) {
                is PdfBuildResult.Built -> built.bytes
                PdfBuildResult.Unavailable -> scannerPdf ?: return@launch fail(ScanProblem.CannotBuild)
                PdfBuildResult.NoPages -> return@launch fail(ScanProblem.NoPages)
                is PdfBuildResult.UnreadablePage -> return@launch fail(ScanProblem.UnreadablePage)
            }
            holder.put(listOf(UploadSource.of(fileName, pdf, "application/pdf")))
            _state.update { it.copy(building = false) }
            _effects.send(ScanEffect.OpenUpload)
        }
    }

    private fun fail(problem: ScanProblem) = _state.update { it.copy(building = false, problem = problem) }

    private companion object {
        const val PDF = "pdf"

        fun defaultName(clock: Clock) = "Scan ${DateText.date(DateText.today(clock))}"
    }
}
