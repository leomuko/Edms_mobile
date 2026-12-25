package com.edmsplus.mobile.feature.workflows.signature

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.profile.SignatureRepository
import com.edmsplus.mobile.core.domain.profile.StrokePoint
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.core.navigation.SignatureReady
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

@OptIn(ExperimentalCoroutinesApi::class)
class CreateSignatureViewModel(
    private val signatures: SignatureRepository,
    private val results: NavResults,
    private val oneTime: OneTimeSignatureHolder,
) : ViewModel() {
    private val _state = MutableStateFlow(CreateSignatureUiState())
    val state: StateFlow<CreateSignatureUiState> = _state.asStateFlow()

    private val _effects = Channel<CreateSignatureEffect>(Channel.BUFFERED)
    val effects: Flow<CreateSignatureEffect> = _effects.receiveAsFlow()

    private val retries = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            retries.flatMapLatest { signatures.saved() }.collect { saved -> _state.update { it.copy(saved = saved) } }
        }
    }

    fun onAction(action: CreateSignatureAction) {
        when (action) {
            is CreateSignatureAction.ModeChanged -> _state.update { it.copy(mode = action.mode, signatureEmpty = false) }
            is CreateSignatureAction.StrokesChanged -> _state.update { it.copy(strokes = action.strokes, signatureEmpty = false) }
            is CreateSignatureAction.ImagePicked -> _state.update { it.copy(image = action.content, imageProblem = null, signatureEmpty = false) }
            is CreateSignatureAction.ImageRejected -> _state.update { it.copy(imageProblem = action.problem) }
            CreateSignatureAction.ClearImage -> _state.update { it.copy(image = null, imageProblem = null) }
            is CreateSignatureAction.CodeChanged ->
                _state.update { it.copy(code = action.code.filter(Char::isDigit).take(CODE_LENGTH), codeError = false) }
            CreateSignatureAction.RequestCode -> requestCode()
            CreateSignatureAction.Save -> save()
            CreateSignatureAction.UseOnce -> useOnce()
            CreateSignatureAction.Retry -> retries.update { it + 1 }
        }
    }

    private fun requestCode() {
        if (_state.value.codeSending) return
        _state.update { it.copy(codeSending = true) }
        viewModelScope.launch {
            val result = signatures.requestChangeCode()
            _state.update { it.copy(codeSending = false, codeSent = it.codeSent || result is DataResult.Success) }
            _effects.send(if (result is DataResult.Success) CreateSignatureEffect.CodeSent else CreateSignatureEffect.CodeNotSent)
        }
    }

    /** Nothing is saved, so no emailed code is needed: only offered while signing. */
    private fun useOnce() {
        val s = _state.value
        if (s.saving) return
        val artwork = artworkOf(s)
        if (artwork == null) {
            _state.update { it.copy(signatureEmpty = true) }
            return
        }
        oneTime.set(artwork)
        _effects.trySend(CreateSignatureEffect.Finished)
    }

    private fun save() {
        val s = _state.value
        if (s.saving) return
        val artwork = artworkOf(s)
        if (artwork == null) {
            _state.update { it.copy(signatureEmpty = true) }
            return
        }
        if (s.needsCode && s.code.length != CODE_LENGTH) {
            _state.update { it.copy(codeError = true) }
            return
        }
        _state.update { it.copy(saving = true, failure = null, codeError = false, signatureEmpty = false) }
        viewModelScope.launch {
            when (val result = signatures.save(artwork, s.code.takeIf { s.needsCode })) {
                is DataResult.Success -> {
                    results.send(SignatureReady(imageId = result.value.updatedAt.toString()))
                    _state.update { it.copy(saving = false) }
                    _effects.send(CreateSignatureEffect.Finished)
                }
                is DataResult.Failure -> _state.update { it.copy(saving = false).withFailure(result.error) }
            }
        }
    }

    private fun artworkOf(s: CreateSignatureUiState): SignatureArtwork? = when (s.mode) {
        SignatureMode.Draw -> s.strokes.takeIf { s.hasArtwork }?.let { strokes ->
            SignatureArtwork.Drawn(strokes.map { stroke -> stroke.points.map { StrokePoint(it.x, it.y) } })
        }
        SignatureMode.Upload -> s.image?.let { SignatureArtwork.Image(it) }
    }
}

private fun CreateSignatureUiState.withFailure(error: DataError): CreateSignatureUiState = when (error) {
    is DataError.Validation -> copy(codeError = "code" in error.fields, signatureEmpty = "signature" in error.fields, failure = null)
    DataError.Offline -> copy(failure = SaveFailure.Offline)
    else -> copy(failure = SaveFailure.Other)
}
