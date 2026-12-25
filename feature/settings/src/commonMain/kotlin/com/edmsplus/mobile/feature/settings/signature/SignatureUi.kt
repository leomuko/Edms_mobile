package com.edmsplus.mobile.feature.settings.signature

import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.profile.SavedSignature

data class SignatureUiState(val saved: LoadState<SavedSignature?> = LoadState.Loading)

sealed interface SignatureAction {
    /** Both "Create" and "Replace" open the signature flow; the flow asks for the e-mailed code when needed. */
    data object OpenEditor : SignatureAction
    data object Retry : SignatureAction
}

sealed interface SignatureEffect {
    data class Navigate(val key: NavKey) : SignatureEffect
    data object Updated : SignatureEffect
}
