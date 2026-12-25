package com.edmsplus.mobile.feature.workflows.sign

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.workflows.SignatureOptions
import com.edmsplus.mobile.core.platform.PdfDocument
import com.edmsplus.mobile.core.platform.PdfError

data class SignTarget(val fileId: FileId, val name: String)

sealed interface SignSetup {
    data object Loading : SignSetup
    data class Failed(val error: DataError) : SignSetup
    /** Nothing here is waiting for the user's signature (already signed, or not their turn). */
    data object NothingToSign : SignSetup
    data object Ready : SignSetup
}

sealed interface SignDocumentState {
    data object Loading : SignDocumentState
    data class Failed(val reason: Reason) : SignDocumentState {
        enum class Reason { Offline, Unreadable, PasswordProtected, Other }
    }
    data class Ready(val pdf: PdfDocument) : SignDocumentState
}

sealed interface SignatureState {
    data object Loading : SignatureState
    /** The user has not saved a signature yet. */
    data object Missing : SignatureState
    data class Failed(val error: DataError) : SignatureState
    data class Ready(val artwork: SignatureArtwork) : SignatureState
}

enum class SignPhase { Editing, Confirming, Signing, Finished }

/** Shown above the page while the placement and options stay as the user left them. */
enum class SignFailure { Conflict, Forbidden, Offline, SignatureMissing, BadPlacement, NotConfirmed, Other }

data class SignUiState(
    val title: String = "",
    val setup: SignSetup = SignSetup.Loading,
    /** The documents that need the user's signature, fixed when the flow opens so "1 of 2" does not shift. */
    val targets: List<SignTarget> = emptyList(),
    val index: Int = 0,
    val document: SignDocumentState = SignDocumentState.Loading,
    val signature: SignatureState = SignatureState.Loading,
    /** Current page, starting at 1. */
    val page: Int = 1,
    val box: PlacementBox? = null,
    val options: SignatureOptions = SignatureOptions(),
    val phase: SignPhase = SignPhase.Editing,
    val failure: SignFailure? = null,
    val signerName: String = "",
    /** The signature was made with "Use once" and is not saved. */
    val isOneTime: Boolean = false,
) {
    val current: SignTarget? get() = targets.getOrNull(index)
    val pageCount: Int get() = (document as? SignDocumentState.Ready)?.pdf?.pageCount ?: 0

    /** Page height over width, 1.41 (A4) until the page is known. */
    val pageAspect: Float
        get() = (document as? SignDocumentState.Ready)?.pdf?.pageSizes?.getOrNull(page - 1)?.aspectRatio ?: 1.41f

    val captionLines: Int
        get() = (if (options.includeName && signerName.isNotBlank()) 1 else 0) + (if (options.includeDate) 1 else 0)

    /** Page shape for placement maths, allowing for the caption under the ink. */
    val placementAspect: Float get() = PlacementMath.placementAspect(pageAspect, captionLines)

    val canGrow: Boolean get() = box?.let { PlacementMath.canGrow(it, placementAspect) } == true
    val canShrink: Boolean get() = box?.let { PlacementMath.canShrink(it, placementAspect) } == true

    val canSign: Boolean
        get() = phase == SignPhase.Editing && box != null && document is SignDocumentState.Ready && signature is SignatureState.Ready
}

data class ConfirmPrompt(val title: String, val subtitle: String?)

sealed interface SignAction {
    data object Retry : SignAction
    data class PageSelected(val page: Int) : SignAction
    /** A tap on the page. Centre of the signature as fractions of the page. */
    data class PlaceAt(val x: Float, val y: Float) : SignAction
    data class Dragged(val dx: Float, val dy: Float) : SignAction
    data class Resized(val dWidth: Float) : SignAction
    data class PresetSelected(val preset: PlacementPreset) : SignAction
    data class IncludeNameChanged(val include: Boolean) : SignAction
    data class IncludeDateChanged(val include: Boolean) : SignAction
    /** [prompt] is the text of the biometric prompt, resolved by the screen so the ViewModel holds no resources. */
    data class SignClicked(val prompt: ConfirmPrompt) : SignAction
    data object ConfirmSign : SignAction
    data object DismissConfirm : SignAction
    data object DismissFailure : SignAction
}

sealed interface SignEffect {
    /** The saved signature is missing: create one first. */
    data object CreateSignature : SignEffect
    data class DocumentSigned(val number: Int, val of: Int) : SignEffect
}

internal fun PdfError.toReason(): SignDocumentState.Failed.Reason = when (this) {
    PdfError.PasswordProtected -> SignDocumentState.Failed.Reason.PasswordProtected
    PdfError.Corrupt, PdfError.Unsupported -> SignDocumentState.Failed.Reason.Unreadable
}
