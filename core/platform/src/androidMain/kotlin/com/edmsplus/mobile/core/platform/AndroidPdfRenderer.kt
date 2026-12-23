package com.edmsplus.mobile.core.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer as FrameworkPdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal class AndroidPdfRenderer(
    context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : PdfRenderer {
    private val directory = File(context.cacheDir, "pdf")

    override suspend fun open(bytes: ByteArray): PdfOpenResult = withContext(dispatcher) {
        directory.mkdirs()
        deleteStale()
        // The framework renderer needs a seekable file descriptor, so the bytes go to a private temp file.
        val file = File(directory, "${UUID.randomUUID()}.pdf")
        try {
            file.writeBytes(bytes)
            ensureActive()
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = try {
                FrameworkPdfRenderer(descriptor)
            } catch (e: Exception) {
                descriptor.close()
                throw e
            }
            val sizes = (0 until renderer.pageCount).map { index ->
                renderer.openPage(index).use { PdfPageSize(it.width.toFloat(), it.height.toFloat()) }
            }
            PdfOpenResult.Opened(AndroidPdfDocument(renderer, descriptor, file, sizes, dispatcher))
        } catch (_: SecurityException) {
            file.delete()
            PdfOpenResult.Failed(PdfError.PasswordProtected)
        } catch (_: IOException) {
            file.delete()
            PdfOpenResult.Failed(PdfError.Corrupt)
        } catch (_: IllegalArgumentException) {
            file.delete()
            PdfOpenResult.Failed(PdfError.Corrupt)
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            file.delete()
            throw e
        }
    }

    /** Temp files left by a killed process. Documents opened in the last hour are kept. */
    private fun deleteStale() {
        val limit = System.currentTimeMillis() - 60 * 60 * 1000L
        directory.listFiles()?.filter { it.lastModified() < limit }?.forEach { it.delete() }
    }
}

private class AndroidPdfDocument(
    private val renderer: FrameworkPdfRenderer,
    private val descriptor: ParcelFileDescriptor,
    private val file: File,
    override val pageSizes: List<PdfPageSize>,
    private val dispatcher: CoroutineDispatcher,
) : PdfDocument {
    override val pageCount: Int = pageSizes.size

    // The framework allows a single open page at a time, so every operation takes this lock.
    private val lock = ReentrantLock()
    private val closeRequested = AtomicBoolean(false)
    private var released = false

    override suspend fun renderPage(pageIndex: Int, widthPx: Int): PdfPageResult {
        if (closeRequested.get()) return PdfPageResult.Closed
        if (pageIndex !in pageSizes.indices) return PdfPageResult.Failed
        return withContext(dispatcher) {
            ensureActive()
            try {
                lock.withLock {
                    try {
                        if (closeRequested.get()) return@withLock PdfPageResult.Closed
                        val size = ImageSizing.renderSize(pageSizes[pageIndex], widthPx)
                        val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
                        // PDF pages are transparent; paint paper white first.
                        bitmap.eraseColor(Color.WHITE)
                        renderer.openPage(pageIndex).use { page ->
                            page.render(bitmap, null, null, FrameworkPdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                        PdfPageResult.Rendered(bitmap.asImageBitmap())
                    } catch (_: IllegalStateException) {
                        PdfPageResult.Failed
                    } catch (_: OutOfMemoryError) {
                        PdfPageResult.Failed
                    }
                }
            } finally {
                // Checked after unlocking: a close() that found the lock taken left the release to us.
                if (closeRequested.get()) close()
            }
        }
    }

    override fun close() {
        closeRequested.set(true)
        // If a render holds the lock it calls close() again when it finishes.
        if (lock.tryLock()) {
            try {
                releaseLocked()
            } finally {
                lock.unlock()
            }
        }
    }

    private fun releaseLocked() {
        if (released) return
        released = true
        renderer.close()
        descriptor.close()
        file.delete()
    }
}
