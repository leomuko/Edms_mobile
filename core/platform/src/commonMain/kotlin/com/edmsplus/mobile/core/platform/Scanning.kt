package com.edmsplus.mobile.core.platform

import androidx.compose.runtime.Composable

/** Pages as JPEG bytes in reading order, plus the scanner's own PDF when it produced one. */
class ScannedDocument(val pages: List<ByteArray>, val pdf: ByteArray?)

sealed interface ScanResult {
    data class Scanned(val document: ScannedDocument) : ScanResult
    data object Cancelled : ScanResult
    /** The scanner can't run here (no Play services, module not downloaded, unsupported platform). */
    data class Unavailable(val reason: String?) : ScanResult
}

interface DocumentScanner {
    suspend fun scan(maxPages: Int = 20): ScanResult
}

@Composable
expect fun rememberDocumentScanner(): DocumentScanner

sealed interface QrScanResult {
    data class Scanned(val value: String) : QrScanResult
    data object Cancelled : QrScanResult
    data class Unavailable(val reason: String?) : QrScanResult
}

/** Full-screen QR scanner. On Android it needs no camera permission (Google code scanner). */
interface QrScanner {
    suspend fun scan(): QrScanResult
}

@Composable
expect fun rememberQrScanner(): QrScanner
