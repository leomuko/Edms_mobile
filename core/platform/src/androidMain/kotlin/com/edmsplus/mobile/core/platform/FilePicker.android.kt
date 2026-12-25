package com.edmsplus.mobile.core.platform

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private class DocumentRequest(val mimeTypes: List<String>, val multiple: Boolean)
private class PhotoRequest(val multiple: Boolean, val maxItems: Int)

private fun Intent?.toUris(): List<Uri> {
    if (this == null) return emptyList()
    val clip = clipData
    if (clip != null && clip.itemCount > 0) return (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
    return listOfNotNull(data)
}

private class DocumentContract : ActivityResultContract<DocumentRequest, List<Uri>>() {
    override fun createIntent(context: Context, input: DocumentRequest): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(if (input.mimeTypes.size == 1) input.mimeTypes.first() else "*/*")
            .putExtra(Intent.EXTRA_MIME_TYPES, input.mimeTypes.toTypedArray())
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, input.multiple)

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> =
        if (resultCode == android.app.Activity.RESULT_OK) intent.toUris() else emptyList()
}

private class PhotoContract : ActivityResultContract<PhotoRequest, List<Uri>>() {
    override fun createIntent(context: Context, input: PhotoRequest): Intent {
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        return if (input.multiple && input.maxItems > 1) {
            ActivityResultContracts.PickMultipleVisualMedia(input.maxItems).createIntent(context, request)
        } else {
            ActivityResultContracts.PickVisualMedia().createIntent(context, request)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> =
        if (resultCode == android.app.Activity.RESULT_OK) intent.toUris() else emptyList()
}

@Composable
actual fun rememberFilePicker(): FilePicker {
    val appContext = LocalContext.current.applicationContext
    val documents = remember { ResultBridge<DocumentRequest, List<Uri>>() }
    val photos = remember { ResultBridge<PhotoRequest, List<Uri>>() }
    val documentLauncher = rememberLauncherForActivityResult(DocumentContract()) { documents.deliver(it) }
    val photoLauncher = rememberLauncherForActivityResult(PhotoContract()) { photos.deliver(it) }
    documents.launch = { documentLauncher.launch(it) }
    photos.launch = { photoLauncher.launch(it) }
    return remember(appContext) { AndroidFilePicker(appContext.contentResolver, documents, photos) }
}

private class AndroidFilePicker(
    private val resolver: ContentResolver,
    private val documents: ResultBridge<DocumentRequest, List<Uri>>,
    private val photos: ResultBridge<PhotoRequest, List<Uri>>,
) : FilePicker {

    override suspend fun pickFiles(mimeTypes: List<String>, allowMultiple: Boolean): PickResult {
        val types = mimeTypes.ifEmpty { listOf("*/*") }
        val uris = documents.request(DocumentRequest(types, allowMultiple)) ?: return PickResult.Unavailable
        return toResult(if (allowMultiple) uris else uris.take(1))
    }

    override suspend fun pickPhotos(allowMultiple: Boolean, maxItems: Int): PickResult {
        val uris = photos.request(PhotoRequest(allowMultiple, maxItems)) ?: return PickResult.Unavailable
        return toResult(uris.take(maxItems.coerceAtLeast(1)))
    }

    private suspend fun toResult(uris: List<Uri>): PickResult {
        if (uris.isEmpty()) return PickResult.Cancelled
        val files = withContext(Dispatchers.IO) { uris.map(::describe) }
        return PickResult.Picked(files)
    }

    private fun describe(uri: Uri): PickedFile {
        var name: String? = null
        var size: Long? = null
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { name = cursor.getString(it) }
                cursor.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !cursor.isNull(it) }?.let { size = cursor.getLong(it) }
            }
        }
        val fileName = FileNames.sanitize(name ?: uri.lastPathSegment.orEmpty())
        val mime = resolver.getType(uri) ?: FileNames.mimeTypeForExtension(FileNames.extensionOf(fileName))
        return PickedFile(fileName, size, mime, uri.toString()) { maxBytes -> read(uri, size, maxBytes) }
    }

    /** Null when the file is larger than [maxBytes]. Throws [IOException] if it is no longer readable. */
    private suspend fun read(uri: Uri, declaredSize: Long?, maxBytes: Long): ByteArray? = withContext(Dispatchers.IO) {
        val context = currentCoroutineContext()
        // Opened before the size check, so a file that has gone fails whatever its size.
        val input = resolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
        input.use { stream ->
            if (declaredSize != null && declaredSize > maxBytes) return@withContext null
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                context.ensureActive()
                val count = stream.read(buffer)
                if (count < 0) break
                // Providers may report no size, or a wrong one.
                if (out.size() + count > maxBytes) return@withContext null
                out.write(buffer, 0, count)
            }
            out.toByteArray()
        }
    }
}
