package com.edmsplus.mobile.core.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image

// Pickers, scanners and PDF work need UIKit view-controller plumbing; they arrive with the iOS screens.

@Composable
actual fun rememberFilePicker(): FilePicker = remember {
    object : FilePicker {
        override suspend fun pickFiles(mimeTypes: List<String>, allowMultiple: Boolean) = PickResult.Unavailable
        override suspend fun pickPhotos(allowMultiple: Boolean, maxItems: Int) = PickResult.Unavailable
    }
}

@Composable
actual fun rememberDocumentScanner(): DocumentScanner = remember {
    object : DocumentScanner {
        override suspend fun scan(maxPages: Int) = ScanResult.Unavailable("Not available on iOS yet")
    }
}

@Composable
actual fun rememberQrScanner(): QrScanner = remember {
    object : QrScanner {
        override suspend fun scan() = QrScanResult.Unavailable("Not available on iOS yet")
    }
}

@Composable
actual fun rememberNotificationPermission(): NotificationPermission = remember {
    object : NotificationPermission {
        override val status = NotificationPermissionStatus.Unavailable
        override suspend fun request() = NotificationPermissionStatus.Unavailable
        override fun openSettings() = Unit
    }
}

@Composable
actual fun SecureScreen(enabled: Boolean) = Unit

internal class IosPdfRenderer : PdfRenderer {
    override suspend fun open(bytes: ByteArray): PdfOpenResult = PdfOpenResult.Failed(PdfError.Unsupported)
}

internal class IosImagesToPdf : ImagesToPdf {
    override suspend fun shrink(photo: ByteArray): ByteArray? = photo

    override suspend fun build(pages: List<ByteArray>): PdfBuildResult =
        if (pages.isEmpty()) PdfBuildResult.NoPages else PdfBuildResult.Unavailable
}

// Skia decodes at full size and applies EXIF orientation; no down-sampling on iOS yet.
internal class IosImageDecoder(private val dispatcher: CoroutineDispatcher = Dispatchers.Default) : ImageDecoder {
    override suspend fun decode(bytes: ByteArray, maxDimensionPx: Int): ImageDecodeResult = withContext(dispatcher) {
        try {
            val image = Image.makeFromEncoded(bytes)
            ImageDecodeResult.Decoded(image.toComposeImageBitmap(), ImageSize(image.width, image.height))
        } catch (_: IllegalArgumentException) {
            ImageDecodeResult.Failed
        }
    }
}
