package com.edmsplus.mobile.core.platform

import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

internal sealed interface TaskOutcome<out T> {
    data class Success<T>(val value: T) : TaskOutcome<T>
    data class Failure(val error: Exception) : TaskOutcome<Nothing>
    data object Cancelled : TaskOutcome<Nothing>
}

/** Awaits a Play services task without the extra coroutines-play-services dependency. */
internal suspend fun <T> Task<T>.awaitOutcome(): TaskOutcome<T> = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { if (continuation.isActive) continuation.resume(TaskOutcome.Success(it)) }
    addOnFailureListener { if (continuation.isActive) continuation.resume(TaskOutcome.Failure(it)) }
    addOnCanceledListener { if (continuation.isActive) continuation.resume(TaskOutcome.Cancelled) }
}
