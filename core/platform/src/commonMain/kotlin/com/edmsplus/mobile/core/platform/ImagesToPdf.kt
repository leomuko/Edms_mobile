package com.edmsplus.mobile.core.platform

sealed interface PdfBuildResult {
    data class Built(val bytes: ByteArray) : PdfBuildResult
    data object NoPages : PdfBuildResult
    /** The page at [index] is not a decodable image. */
    data class UnreadablePage(val index: Int) : PdfBuildResult
    data object Unavailable : PdfBuildResult
}

/** Builds one PDF from page images (JPEG/PNG bytes), one image per page, in order. */
interface ImagesToPdf {
    /** A photo reduced to page size, so a whole document of them fits in memory. Null when it is not a decodable image. */
    suspend fun shrink(photo: ByteArray): ByteArray?

    suspend fun build(pages: List<ByteArray>): PdfBuildResult
}
