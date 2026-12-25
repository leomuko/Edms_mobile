package com.edmsplus.mobile.core.ui

import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.platform.PickedFile

/** Larger files are handed over by reference, so uploading several never fills the memory. */
const val MAX_BYTES_IN_MEMORY: Long = 10L * 1024 * 1024

/** What to upload for a file from the device. Fails like [PickedFile.read] when the file has gone. */
suspend fun PickedFile.toContent(): FileContent =
    readUpTo(MAX_BYTES_IN_MEMORY)?.let { FileContent.Bytes(it, mimeType) } ?: FileContent.Reference(uri, mimeType)

/** The real size when the content is loaded, otherwise what the device [reported]. */
fun FileContent.sizeOr(reported: Long?): Long = (this as? FileContent.Bytes)?.bytes?.size?.toLong() ?: reported ?: 0L
