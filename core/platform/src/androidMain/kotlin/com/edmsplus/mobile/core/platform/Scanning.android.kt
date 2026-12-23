package com.edmsplus.mobile.core.platform

import android.app.Activity
import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
actual fun rememberDocumentScanner(): DocumentScanner {
    val activity = LocalActivity.current
    val bridge = remember { ResultBridge<IntentSenderRequest, ActivityResult>() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { bridge.deliver(it) }
    bridge.launch = { launcher.launch(it) }
    return remember(activity) { AndroidDocumentScanner(activity, bridge) }
}

private class AndroidDocumentScanner(
    private val activity: Activity?,
    private val bridge: ResultBridge<IntentSenderRequest, ActivityResult>,
) : DocumentScanner {

    override suspend fun scan(maxPages: Int): ScanResult {
        val host = activity ?: return ScanResult.Unavailable("No screen to host the scanner")
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(maxPages.coerceAtLeast(1))
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG, GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()

        val sender = when (val outcome = GmsDocumentScanning.getClient(options).getStartScanIntent(host).awaitOutcome()) {
            is TaskOutcome.Success -> outcome.value
            is TaskOutcome.Failure -> return ScanResult.Unavailable(outcome.error.message)
            TaskOutcome.Cancelled -> return ScanResult.Cancelled
        }
        val result = bridge.request(IntentSenderRequest.Builder(sender).build())
            ?: return ScanResult.Unavailable("Scanner is not attached to a screen")
        if (result.resultCode != Activity.RESULT_OK) return ScanResult.Cancelled
        val scanned = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            ?: return ScanResult.Cancelled

        val resolver = host.applicationContext.contentResolver
        return withContext(Dispatchers.IO) {
            val pages = scanned.pages.orEmpty().mapNotNull { resolver.readBytes(it.imageUri) }
            val pdf = scanned.pdf?.uri?.let { resolver.readBytes(it) }
            if (pages.isEmpty()) ScanResult.Cancelled else ScanResult.Scanned(ScannedDocument(pages, pdf))
        }
    }

    private fun ContentResolver.readBytes(uri: Uri): ByteArray? = openInputStream(uri)?.use { it.readBytes() }
}

@Composable
actual fun rememberQrScanner(): QrScanner {
    val activity = LocalActivity.current
    return remember(activity) { AndroidQrScanner(activity) }
}

private class AndroidQrScanner(private val activity: Activity?) : QrScanner {
    override suspend fun scan(): QrScanResult {
        val host = activity ?: return QrScanResult.Unavailable("No screen to host the scanner")
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        return when (val outcome = GmsBarcodeScanning.getClient(host, options).startScan().awaitOutcome()) {
            is TaskOutcome.Success -> outcome.value.rawValue
                ?.let { QrScanResult.Scanned(it) }
                ?: QrScanResult.Unavailable("The code has no readable text")
            is TaskOutcome.Failure -> {
                val error = outcome.error
                if (error is MlKitException && error.errorCode == MlKitException.CODE_SCANNER_CANCELLED) {
                    QrScanResult.Cancelled
                } else {
                    QrScanResult.Unavailable(error.message)
                }
            }
            TaskOutcome.Cancelled -> QrScanResult.Cancelled
        }
    }
}
