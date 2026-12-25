package com.edmsplus.mobile.core.platform

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal class DecodedBitmap(val bitmap: Bitmap, val originalSize: ImageSize)

/** Decodes with sub-sampling, applies EXIF orientation, then trims to [maxDimensionPx]. Null if undecodable. */
internal fun decodeBitmap(bytes: ByteArray, maxDimensionPx: Int): DecodedBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val options = BitmapFactory.Options().apply {
        inSampleSize = ImageSizing.sampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
    }
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null

    val oriented = decoded.applyOrientation(readOrientation(bytes))
    val swapped = oriented !== decoded && oriented.width == decoded.height && oriented.width != decoded.width
    val original = if (swapped) ImageSize(bounds.outHeight, bounds.outWidth) else ImageSize(bounds.outWidth, bounds.outHeight)

    val longest = max(oriented.width, oriented.height)
    val result = if (longest > maxDimensionPx) {
        val scale = maxDimensionPx.toFloat() / longest
        Bitmap.createScaledBitmap(
            oriented,
            (oriented.width * scale).toInt().coerceAtLeast(1),
            (oriented.height * scale).toInt().coerceAtLeast(1),
            true,
        )
    } else {
        oriented
    }
    return DecodedBitmap(result, original)
}

private fun readOrientation(bytes: ByteArray): Int = try {
    ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
} catch (_: IOException) {
    ExifInterface.ORIENTATION_NORMAL
}

private fun Bitmap.applyOrientation(orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
        else -> return this
    }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

internal class AndroidImageDecoder(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ImageDecoder {
    override suspend fun decode(bytes: ByteArray, maxDimensionPx: Int): ImageDecodeResult = withContext(dispatcher) {
        val decoded = decodeBitmap(bytes, maxDimensionPx.coerceAtLeast(1))
        if (decoded == null) ImageDecodeResult.Failed else ImageDecodeResult.Decoded(decoded.bitmap.asImageBitmap(), decoded.originalSize)
    }
}

internal class AndroidImagesToPdf(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ImagesToPdf {

    override suspend fun shrink(photo: ByteArray): ByteArray? = withContext(dispatcher) { toPageJpeg(photo) }

    override suspend fun build(pages: List<ByteArray>): PdfBuildResult {
        if (pages.isEmpty()) return PdfBuildResult.NoPages
        return withContext(dispatcher) {
            val ready = pages.mapIndexed { index, bytes ->
                ensureActive()
                page(bytes) ?: toPageJpeg(bytes)?.let(::page) ?: return@withContext PdfBuildResult.UnreadablePage(index)
            }
            PdfBuildResult.Built(JpegPdf.write(ready))
        }
    }

    /** The image as it is, when it can go straight into the PDF: an upright JPEG that is no larger than a page needs. */
    private fun page(bytes: ByteArray): JpegPdf.Page? {
        val info = JpegInfo.of(bytes) ?: return null
        val fits = max(info.width, info.height) <= MAX_PAGE_IMAGE_PX && min(info.width, info.height) > 0
        val upright = readOrientation(bytes) in setOf(ExifInterface.ORIENTATION_NORMAL, ExifInterface.ORIENTATION_UNDEFINED)
        return if (fits && upright && info.channels in setOf(1, 3)) JpegPdf.Page(bytes, info) else null
    }

    private fun toPageJpeg(image: ByteArray): ByteArray? {
        val bitmap = decodeBitmap(image, MAX_PAGE_IMAGE_PX)?.bitmap ?: return null
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, PAGE_JPEG_QUALITY, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    private companion object {
        /** About 200 dpi on A4: sharp enough to read, keeps file size and memory sensible. */
        const val MAX_PAGE_IMAGE_PX = 1654
        const val PAGE_JPEG_QUALITY = 90
    }
}
