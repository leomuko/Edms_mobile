package com.edmsplus.mobile.core.platform

import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Turns an Activity-result launcher into a suspend call. One request at a time; a second caller waits.
 * Cancelling the caller drops the pending request, so a late result is ignored instead of leaking.
 */
internal class ResultBridge<I, O> {
    private val mutex = Mutex()
    private var pending: CancellableContinuation<O>? = null

    /** Set from composition once the launcher exists. */
    var launch: ((I) -> Unit)? = null

    /** Returns null when no launcher is attached (not in composition). */
    suspend fun request(input: I): O? = mutex.withLock {
        val launcher = launch ?: return null
        suspendCancellableCoroutine { continuation ->
            pending = continuation
            continuation.invokeOnCancellation { pending = null }
            launcher(input)
        }
    }

    fun deliver(result: O) {
        val continuation = pending ?: return
        pending = null
        if (continuation.isActive) continuation.resume(result)
    }
}
