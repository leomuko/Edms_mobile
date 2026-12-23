package com.edmsplus.mobile.feature.workflows.signature

import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.core.domain.session.SessionOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A signature chosen with "Use once". It lives in memory only: it is never saved, never put in a navigation
 * key and never written to saved state. The creator sets it, the signing flow uses it for every document of
 * that session and clears it when the flow ends. ASSUMPTION(api): the real API takes the image with the sign call.
 */
class OneTimeSignatureHolder : SessionBound {
    private val _artwork = MutableStateFlow<SignatureArtwork?>(null)
    val artwork: StateFlow<SignatureArtwork?> = _artwork.asStateFlow()

    fun set(artwork: SignatureArtwork) {
        _artwork.value = artwork
    }

    fun clear() {
        _artwork.value = null
    }

    override fun onOwnerChanged(from: SessionOwner?, to: SessionOwner?) = clear()
}
