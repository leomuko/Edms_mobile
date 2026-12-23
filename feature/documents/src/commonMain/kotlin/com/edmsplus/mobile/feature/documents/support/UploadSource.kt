package com.edmsplus.mobile.feature.documents.support

import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.core.domain.session.SessionOwner
import com.edmsplus.mobile.core.platform.PickResult
import com.edmsplus.mobile.core.platform.PickedFile
import com.edmsplus.mobile.core.ui.toContent
import kotlin.coroutines.cancellation.CancellationException

/**
 * Something the user chose to upload. The content is read when the upload starts, so a long list of picked
 * files does not sit in memory. [read] gives null when the file is no longer readable.
 */
class UploadSource(
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    private val reader: suspend () -> FileContent?,
) {
    suspend fun read(): FileContent? = reader()

    companion object {
        fun of(file: PickedFile): UploadSource =
            UploadSource(file.name, file.sizeBytes ?: 0L, file.mimeType) { readOrNull { file.toContent() } }

        fun of(name: String, bytes: ByteArray, mimeType: String): UploadSource =
            UploadSource(name, bytes.size.toLong(), mimeType) { FileContent.Bytes(bytes, mimeType) }
    }
}

/**
 * Runs [block] and gives null when reading failed. The platform reads throw an IO exception when the
 * file has gone; cancellation is rethrown so a cancelled upload still stops.
 */
suspend fun <T> readOrNull(block: suspend () -> T): T? = try {
    block()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}

/** What happened to a picker result handed to [PickedSourceHolder.accept]. */
enum class IntakeOutcome { Handed, Nothing, Unavailable }

/**
 * Carries picked files from the picker or scanner to the Upload screen. Files do not fit in a navigation
 * key, so the sender puts them here and the Upload screen takes them once.
 */
class PickedSourceHolder : SessionBound {
    private var pending: List<UploadSource>? = null

    fun put(sources: List<UploadSource>) {
        pending = sources.takeIf { it.isNotEmpty() }
    }

    /** Returns what was handed over and forgets it, so reopening the screen starts empty. */
    fun take(): List<UploadSource>? = pending.also { pending = null }

    fun accept(result: PickResult): IntakeOutcome = when (result) {
        is PickResult.Picked -> {
            put(result.files.map(UploadSource::of))
            IntakeOutcome.Handed
        }
        PickResult.Cancelled -> IntakeOutcome.Nothing
        PickResult.Unavailable -> IntakeOutcome.Unavailable
    }

    override fun onOwnerChanged(from: SessionOwner?, to: SessionOwner?) {
        pending = null
    }
}
