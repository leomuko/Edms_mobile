package com.edmsplus.mobile.feature.workflows.signature

import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.components.SignatureStroke
import com.edmsplus.mobile.core.designsystem.components.hasInk
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.profile.SavedSignature

enum class SignatureMode { Draw, Upload }

enum class ImageProblem { NotAnImage, TooLarge, Unreadable }

const val CODE_LENGTH = 6
const val MAX_IMAGE_BYTES = 5L * 1024 * 1024

data class CreateSignatureUiState(
    val mode: SignatureMode = SignatureMode.Draw,
    val strokes: List<SignatureStroke> = emptyList(),
    val image: FileContent.Bytes? = null,
    val imageProblem: ImageProblem? = null,
    val saved: LoadState<SavedSignature?> = LoadState.Loading,
    val code: String = "",
    val codeSending: Boolean = false,
    val codeSent: Boolean = false,
    /** The code is wrong or missing. */
    val codeError: Boolean = false,
    val signatureEmpty: Boolean = false,
    val saving: Boolean = false,
    val failure: SaveFailure? = null,
) {
    /** A saved signature can only be replaced with the emailed code. */
    val needsCode: Boolean get() = (saved as? LoadState.Content)?.value != null
    val hasArtwork: Boolean get() = if (mode == SignatureMode.Draw) strokes.hasInk() else image != null
    val canUseOnce: Boolean get() = hasArtwork && !saving
    val canSave: Boolean
        get() = saved is LoadState.Content && hasArtwork && !saving && (!needsCode || code.length == CODE_LENGTH)
}

enum class SaveFailure { Offline, Other }

sealed interface CreateSignatureAction {
    data class ModeChanged(val mode: SignatureMode) : CreateSignatureAction
    data class StrokesChanged(val strokes: List<SignatureStroke>) : CreateSignatureAction
    data class ImagePicked(val content: FileContent.Bytes) : CreateSignatureAction
    data class ImageRejected(val problem: ImageProblem) : CreateSignatureAction
    data object ClearImage : CreateSignatureAction
    data class CodeChanged(val code: String) : CreateSignatureAction
    data object RequestCode : CreateSignatureAction
    data object Save : CreateSignatureAction
    /** Sign with this artwork only; nothing is saved. */
    data object UseOnce : CreateSignatureAction
    data object Retry : CreateSignatureAction
}

sealed interface CreateSignatureEffect {
    /** Saved and announced through NavResults: leave the screen. */
    data object Finished : CreateSignatureEffect
    data object CodeSent : CreateSignatureEffect
    data object CodeNotSent : CreateSignatureEffect
}

/** Null when [sizeBytes] and [mimeType] are fine for a signature image. */
fun checkSignatureImage(mimeType: String?, sizeBytes: Long?): ImageProblem? = when {
    mimeType == null || !mimeType.startsWith("image/") -> ImageProblem.NotAnImage
    sizeBytes != null && sizeBytes > MAX_IMAGE_BYTES -> ImageProblem.TooLarge
    else -> null
}
