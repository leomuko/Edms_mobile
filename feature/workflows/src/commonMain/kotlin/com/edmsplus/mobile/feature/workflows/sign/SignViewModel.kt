package com.edmsplus.mobile.feature.workflows.sign

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.FilePreview
import com.edmsplus.mobile.core.domain.profile.SavedSignature
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.profile.SignatureRepository
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.workflows.SignatureOptions
import com.edmsplus.mobile.core.domain.workflows.WorkflowRepository
import com.edmsplus.mobile.core.platform.BiometricAuthenticator
import com.edmsplus.mobile.core.platform.BiometricAvailability
import com.edmsplus.mobile.core.platform.BiometricResult
import com.edmsplus.mobile.core.platform.PdfDocument
import com.edmsplus.mobile.core.platform.PdfOpenResult
import com.edmsplus.mobile.core.platform.PdfRenderer
import com.edmsplus.mobile.feature.workflows.signature.OneTimeSignatureHolder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SignViewModel(
    private val workflowId: WorkflowId,
    private val workflows: WorkflowRepository,
    private val signatures: SignatureRepository,
    private val documents: DocumentsRepository,
    private val pdfRenderer: PdfRenderer,
    private val biometrics: BiometricAuthenticator,
    private val oneTime: OneTimeSignatureHolder,
    session: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(
        SignUiState(signerName = (session.session.value as? Session.Active)?.user?.name.orEmpty()),
    )
    val state: StateFlow<SignUiState> = _state.asStateFlow()

    private val _effects = Channel<SignEffect>(Channel.BUFFERED)
    val effects: Flow<SignEffect> = _effects.receiveAsFlow()

    private val retries = MutableStateFlow(0)
    private var openPdf: PdfDocument? = null
    private var askedToCreateSignature = false

    init {
        viewModelScope.launch { load() }
        viewModelScope.launch {
            retries.flatMapLatest { combine(signatures.saved(), oneTime.artwork, ::Pair) }
                .collect { (saved, once) -> onSignature(saved, once) }
        }
    }

    override fun onCleared() {
        // The one-time signature belongs to this signing session only.
        oneTime.clear()
        openPdf?.close()
        openPdf = null
    }

    private suspend fun load() {
        _state.update { it.copy(setup = SignSetup.Loading, document = SignDocumentState.Loading) }
        when (val loaded = workflows.workflow(workflowId).first { it !is LoadState.Loading }) {
            LoadState.Loading -> Unit
            is LoadState.Failed -> _state.update { it.copy(setup = SignSetup.Failed(loaded.error)) }
            is LoadState.Content -> {
                val targets = loaded.value.documentsNeedingMySignature.map { SignTarget(it.file.fileId, it.file.name) }
                if (targets.isEmpty()) {
                    _state.update { it.copy(title = loaded.value.title, setup = SignSetup.NothingToSign) }
                } else {
                    _state.update { it.copy(title = loaded.value.title, targets = targets, index = 0, setup = SignSetup.Ready) }
                    openDocument(targets.first().fileId)
                }
            }
        }
    }

    private fun onSignature(result: LoadState<SavedSignature?>, once: SignatureArtwork?) {
        if (once != null) {
            _state.update { it.copy(signature = SignatureState.Ready(once), isOneTime = true) }
            return
        }
        val current = _state.value
        // A signature already on screen stays when a later load fails, so a placed one is not lost.
        if (result is LoadState.Failed && current.signature is SignatureState.Ready && !current.isOneTime) return
        val signature = when (result) {
            LoadState.Loading -> return
            is LoadState.Failed -> SignatureState.Failed(result.error)
            is LoadState.Content -> result.value?.let { SignatureState.Ready(it.artwork) } ?: SignatureState.Missing
        }
        _state.update { it.copy(signature = signature, isOneTime = false) }
        if (signature == SignatureState.Missing && !askedToCreateSignature) {
            // Once only: a user who backs out of drawing one stays here and sees why they cannot sign.
            askedToCreateSignature = true
            _effects.trySend(SignEffect.CreateSignature)
        }
    }

    private suspend fun openDocument(fileId: FileId) {
        openPdf?.close()
        openPdf = null
        _state.update { it.copy(document = SignDocumentState.Loading, page = 1, box = null) }
        val document = when (val preview = documents.previewOf(fileId)) {
            is DataResult.Failure ->
                SignDocumentState.Failed(
                    if (preview.error == DataError.Offline) SignDocumentState.Failed.Reason.Offline else SignDocumentState.Failed.Reason.Other,
                )
            is DataResult.Success -> {
                val pdf = preview.value as? FilePreview.Pdf
                if (pdf == null) {
                    SignDocumentState.Failed(SignDocumentState.Failed.Reason.Unreadable)
                } else {
                    when (val opened = pdfRenderer.open(pdf.content.bytes)) {
                        is PdfOpenResult.Failed -> SignDocumentState.Failed(opened.error.toReason())
                        is PdfOpenResult.Opened -> {
                            openPdf = opened.document
                            SignDocumentState.Ready(opened.document)
                        }
                    }
                }
            }
        }
        _state.update { it.copy(document = document) }
    }

    fun onAction(action: SignAction) {
        when (action) {
            SignAction.Retry -> retry()
            is SignAction.PageSelected -> selectPage(action.page)
            is SignAction.PlaceAt -> editBox { s -> PlacementMath.centredAt(action.x, action.y, s.box?.width ?: PlacementMath.DEFAULT_WIDTH, s.placementAspect) }
            is SignAction.Dragged -> editExistingBox { s, box -> PlacementMath.moved(box, action.dx, action.dy, s.placementAspect) }
            is SignAction.Resized -> editExistingBox { s, box -> PlacementMath.resized(box, action.dWidth, s.placementAspect) }
            is SignAction.PresetSelected -> editBox { s -> PlacementMath.preset(action.preset, s.box?.width ?: PlacementMath.DEFAULT_WIDTH, s.placementAspect) }
            is SignAction.IncludeNameChanged -> changeOptions { it.copy(includeName = action.include) }
            is SignAction.IncludeDateChanged -> changeOptions { it.copy(includeDate = action.include) }
            is SignAction.SignClicked -> beginSigning(action.prompt)
            SignAction.ConfirmSign -> if (_state.value.phase == SignPhase.Confirming) proceed(prompt = null)
            SignAction.DismissConfirm -> _state.update { if (it.phase == SignPhase.Confirming) it.copy(phase = SignPhase.Editing) else it }
            SignAction.DismissFailure -> _state.update { it.copy(failure = null) }
        }
    }

    private fun retry() {
        // Only what failed loads again: opening the document anew would drop the page and the placed signature.
        val before = _state.value
        if (before.signature is SignatureState.Failed) {
            _state.update { it.copy(signature = SignatureState.Loading) }
            retries.update { it + 1 }
        }
        viewModelScope.launch {
            when {
                before.setup !is SignSetup.Ready -> load()
                before.document is SignDocumentState.Failed -> before.current?.let { openDocument(it.fileId) }
            }
        }
    }

    private fun selectPage(page: Int) = _state.update { s ->
        val count = s.pageCount
        if (count == 0 || s.phase != SignPhase.Editing) return@update s
        val target = page.coerceIn(1, count)
        s.copy(page = target).clampedBox()
    }

    /** A caption line added or removed changes the box height, so the box is pulled back inside the page. */
    private fun changeOptions(change: (SignatureOptions) -> SignatureOptions) = _state.update { s ->
        if (s.phase != SignPhase.Editing) s else s.copy(options = change(s.options)).clampedBox()
    }

    private fun SignUiState.clampedBox(): SignUiState = copy(box = box?.let { PlacementMath.clamp(it, placementAspect) })

    private fun editBox(change: (SignUiState) -> PlacementBox) = _state.update { s ->
        if (s.phase != SignPhase.Editing || s.document !is SignDocumentState.Ready) s else s.copy(box = change(s))
    }

    private fun editExistingBox(change: (SignUiState, PlacementBox) -> PlacementBox) = _state.update { s ->
        val box = s.box
        if (s.phase != SignPhase.Editing || box == null) s else s.copy(box = change(s, box))
    }

    private fun beginSigning(prompt: ConfirmPrompt) {
        if (!_state.value.canSign) return
        if (biometrics.availability() == BiometricAvailability.Available) proceed(prompt)
        else _state.update { it.copy(phase = SignPhase.Confirming, failure = null) }
    }

    /** Moves to Signing before anything is awaited, so a second tap finds the phase taken and does nothing. */
    private fun proceed(prompt: ConfirmPrompt?) {
        val started = _state.updateAndTake { s ->
            if (s.phase == SignPhase.Signing || s.box == null) s to false else s.copy(phase = SignPhase.Signing, failure = null) to true
        }
        if (!started) return
        viewModelScope.launch {
            if (prompt != null) {
                when (biometrics.authenticate(prompt.title, prompt.subtitle)) {
                    BiometricResult.Success -> Unit
                    // No biometrics after all: never sign silently, ask for the confirm step instead.
                    is BiometricResult.Unavailable -> return@launch _state.update { it.copy(phase = SignPhase.Confirming) }
                    BiometricResult.Cancelled -> return@launch backToEditing(null)
                    BiometricResult.LockedOut, is BiometricResult.Failed -> return@launch backToEditing(SignFailure.NotConfirmed)
                }
            }
            sign()
        }
    }

    private fun backToEditing(failure: SignFailure?) = _state.update { it.copy(phase = SignPhase.Editing, failure = failure) }

    private suspend fun sign() {
        val s = _state.value
        val target = s.current
        val box = s.box
        if (target == null || box == null) return backToEditing(null)
        val placement = PlacementMath.toPlacement(s.page, box, s.placementAspect)
        when (val result = workflows.signDocument(workflowId, target.fileId, placement, s.options, oneTime.artwork.value)) {
            is DataResult.Failure -> backToEditing(result.error.toFailure())
            is DataResult.Success -> {
                _effects.send(SignEffect.DocumentSigned(number = s.index + 1, of = s.targets.size))
                if (s.index < s.targets.lastIndex) {
                    val next = s.index + 1
                    _state.update { it.copy(index = next, phase = SignPhase.Editing) }
                    openDocument(s.targets[next].fileId)
                } else {
                    oneTime.clear()
                    _state.update { it.copy(phase = SignPhase.Finished) }
                }
            }
        }
    }
}

private fun DataError.toFailure(): SignFailure = when (this) {
    DataError.Conflict -> SignFailure.Conflict
    DataError.Forbidden -> SignFailure.Forbidden
    DataError.Offline -> SignFailure.Offline
    is DataError.Validation -> when {
        "signature" in fields -> SignFailure.SignatureMissing
        "placement" in fields -> SignFailure.BadPlacement
        else -> SignFailure.Other
    }
    DataError.NotFound, DataError.Unauthorized, is DataError.Unknown -> SignFailure.Other
}

private inline fun <T> MutableStateFlow<T>.updateAndTake(transform: (T) -> Pair<T, Boolean>): Boolean {
    while (true) {
        val prev = value
        val (next, flag) = transform(prev)
        if (compareAndSet(prev, next)) return flag
    }
}
