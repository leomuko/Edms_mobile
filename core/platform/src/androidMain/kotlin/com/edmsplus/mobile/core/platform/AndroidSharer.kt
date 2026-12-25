package com.edmsplus.mobile.core.platform

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class AndroidSharer(
    private val context: Context,
    private val tracker: ActivityTracker,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : Sharer {
    // The provider is declared in the app manifest with this authority and paths from res/xml/file_paths.xml.
    private val authority = "${context.packageName}.fileprovider"
    private val root = File(context.cacheDir, "shared")

    override suspend fun shareFile(bytes: ByteArray, fileName: String, mimeType: String): ShareResult {
        val uri = stage(bytes, fileName) ?: return ShareResult.Failed("Could not prepare the file")
        val send = Intent(Intent.ACTION_SEND)
            .setType(mimeType)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return launch(Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    override fun shareText(text: String, subject: String?): ShareResult {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
            .apply { subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) } }
        return launch(Intent.createChooser(send, null))
    }

    override suspend fun openInOtherApp(bytes: ByteArray, fileName: String, mimeType: String): ShareResult {
        val uri = stage(bytes, fileName) ?: return ShareResult.Failed("Could not prepare the file")
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return launch(view)
    }

    override suspend fun saveToDownloads(bytes: ByteArray, fileName: String, mimeType: String): SaveResult {
        // Before Android 10 this needs the storage permission and a runtime prompt, which the app doesn't have.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return SaveResult.Failed("Saving to Downloads needs Android 10 or later")
        }
        return withContext(io) {
            val resolver = context.contentResolver
            val name = FileNames.sanitize(fileName)
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext SaveResult.Failed("Could not create the file")
            try {
                resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw IOException("Cannot write $uri")
                resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
                SaveResult.Saved(resolver.displayName(uri) ?: name)
            } catch (e: IOException) {
                resolver.delete(uri, null, null)
                SaveResult.Failed(e.message)
            }
        }
    }

    override suspend fun cleanUp() {
        withContext(io) { deleteOlderThan(MAX_AGE_MS) }
    }

    private suspend fun stage(bytes: ByteArray, fileName: String): Uri? = withContext(io) {
        deleteOlderThan(MAX_AGE_MS)
        // One folder per share so two files with the same name never overwrite each other.
        val dir = File(root, UUID.randomUUID().toString())
        val file = File(dir, FileNames.sanitize(fileName))
        try {
            dir.mkdirs()
            file.writeBytes(bytes)
            FileProvider.getUriForFile(context, authority, file)
        } catch (_: IOException) {
            dir.deleteRecursively()
            null
        } catch (_: IllegalArgumentException) {
            dir.deleteRecursively()
            null
        }
    }

    // Receiving apps may read the file after the sheet closes (mail uploads), so keep it for an hour.
    private fun deleteOlderThan(maxAgeMs: Long) {
        val limit = System.currentTimeMillis() - maxAgeMs
        root.listFiles()?.filter { it.lastModified() < limit }?.forEach { it.deleteRecursively() }
    }

    private fun launch(intent: Intent): ShareResult =
        if (tracker.start(intent)) ShareResult.Launched else ShareResult.NoAppAvailable

    private fun android.content.ContentResolver.displayName(uri: Uri): String? =
        query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    private companion object {
        const val MAX_AGE_MS = 60 * 60 * 1000L
    }
}
