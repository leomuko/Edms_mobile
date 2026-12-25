package com.edmsplus.mobile.core.navigation

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filterIsInstance

/** Something a screen hands back to the one that opened it. */
sealed interface NavResult

/** Answer to a [FolderPicker]. [folderId] null is the root. */
data class FolderPicked(val requestId: String, val folderId: String?) : NavResult

/** A signature was drawn or uploaded in [CreateSignature]. [imageId] identifies it in SignatureRepository. */
data class SignatureReady(val imageId: String) : NavResult

/**
 * Carries results between screens. The receiving ViewModel stays alive below the screen that answers, so
 * it collects in `viewModelScope`. Results aren't replayed: a screen opened later must not see old answers.
 */
class NavResults {
    private val _results = MutableSharedFlow<NavResult>(extraBufferCapacity = 8)

    @PublishedApi
    internal val results: Flow<NavResult> = _results.asSharedFlow()

    fun send(result: NavResult) {
        _results.tryEmit(result)
    }

    inline fun <reified T : NavResult> of(): Flow<T> = results.filterIsInstance<T>()
}
