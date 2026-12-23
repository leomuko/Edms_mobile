package com.edmsplus.mobile.core.platform

import androidx.compose.runtime.Composable

/**
 * A file the user chose. The content is read lazily so large files are not loaded just to show a list.
 * On Android the underlying Uri stays readable for the app session.
 */
class PickedFile(
    val name: String,
    /** Null when the provider doesn't report a size. */
    val sizeBytes: Long?,
    val mimeType: String,
    /** The platform's address of the file, for handing over a file too large to load. Empty when there is none. */
    val uri: String = "",
    private val reader: suspend (maxBytes: Long) -> ByteArray?,
) {
    /** Reads the whole file off the main thread. Cancellable. For files known to be small; see [readUpTo]. */
    suspend fun read(): ByteArray = checkNotNull(reader(Long.MAX_VALUE)) { "$name was not read" }

    /** Like [read], but gives null, without loading it, when the file is larger than [maxBytes]. Still fails if the file has gone. */
    suspend fun readUpTo(maxBytes: Long): ByteArray? = reader(maxBytes)

    val extension: String get() = FileNames.extensionOf(name)
}

sealed interface PickResult {
    /** Never empty. */
    data class Picked(val files: List<PickedFile>) : PickResult
    data object Cancelled : PickResult
    data object Unavailable : PickResult
}

interface FilePicker {
    /** Opens the system document picker. [mimeTypes] defaults to any type. */
    suspend fun pickFiles(
        mimeTypes: List<String> = listOf("*/*"),
        allowMultiple: Boolean = true,
    ): PickResult

    /** Opens the system photo picker (no storage permission needed). */
    suspend fun pickPhotos(allowMultiple: Boolean = true, maxItems: Int = 20): PickResult
}

@Composable
expect fun rememberFilePicker(): FilePicker
