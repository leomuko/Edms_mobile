package com.edmsplus.mobile.core.platform

import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PdfPageSize(val width: Float, val height: Float) {
    val aspectRatio: Float get() = if (width <= 0f) 1f else height / width
}

enum class PdfError { Corrupt, PasswordProtected, Unsupported }

sealed interface PdfOpenResult {
    data class Opened(val document: PdfDocument) : PdfOpenResult
    data class Failed(val error: PdfError) : PdfOpenResult
}

sealed interface PdfPageResult {
    data class Rendered(val image: ImageBitmap) : PdfPageResult
    /** The document was closed before or while rendering. */
    data object Closed : PdfPageResult
    data object Failed : PdfPageResult
}

/** An open PDF. Safe to call from any thread; renders are serialised and run off the main thread. */
interface PdfDocument {
    val pageCount: Int
    /** Size of every page in points, available immediately so lists can reserve space. */
    val pageSizes: List<PdfPageSize>
    /** Renders [pageIndex] (0-based) at [widthPx] wide, height from the page's aspect ratio. Cancellable. */
    suspend fun renderPage(pageIndex: Int, widthPx: Int): PdfPageResult
    /** Idempotent. A render in flight finishes first, then resources are released. */
    fun close()
}

interface PdfRenderer {
    suspend fun open(bytes: ByteArray): PdfOpenResult
}

data class ImageSize(val width: Int, val height: Int)

sealed interface ImageDecodeResult {
    data class Decoded(val image: ImageBitmap, val originalSize: ImageSize) : ImageDecodeResult
    data object Failed : ImageDecodeResult
}

/** Decodes encoded images (JPEG, PNG, WebP, HEIC where supported), applying EXIF rotation. */
interface ImageDecoder {
    /** Decodes with the longest side no larger than about [maxDimensionPx] to keep memory bounded. */
    suspend fun decode(bytes: ByteArray, maxDimensionPx: Int = 2048): ImageDecodeResult
}

/** Pure sizing maths shared by the decoders and renderers. */
object ImageSizing {
    /** Largest power-of-two sample size that keeps the longest side at or above [maxDimensionPx]. */
    fun sampleSize(width: Int, height: Int, maxDimensionPx: Int): Int {
        if (width <= 0 || height <= 0 || maxDimensionPx <= 0) return 1
        var sample = 1
        while (max(width, height) / (sample * 2) >= maxDimensionPx) sample *= 2
        return sample
    }

    /** Pixel size for rendering a page at [widthPx], scaled down so it never exceeds [maxPixels]. */
    fun renderSize(page: PdfPageSize, widthPx: Int, maxPixels: Int = 16_000_000): ImageSize {
        val w = widthPx.coerceAtLeast(1)
        val h = (w * page.aspectRatio).roundToInt().coerceAtLeast(1)
        val pixels = w.toLong() * h
        if (pixels <= maxPixels) return ImageSize(w, h)
        val scale = sqrt(maxPixels.toDouble() / pixels)
        return ImageSize((w * scale).roundToInt().coerceAtLeast(1), (h * scale).roundToInt().coerceAtLeast(1))
    }
}
