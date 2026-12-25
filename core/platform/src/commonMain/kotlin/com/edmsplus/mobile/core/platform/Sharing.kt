package com.edmsplus.mobile.core.platform

sealed interface ShareResult {
    /** The system sheet or the other app was opened. It says nothing about whether the user finished. */
    data object Launched : ShareResult
    data object NoAppAvailable : ShareResult
    data class Failed(val message: String?) : ShareResult
}

sealed interface SaveResult {
    /** [fileName] can differ from the requested name when it already existed. */
    data class Saved(val fileName: String) : SaveResult
    data class Failed(val message: String?) : SaveResult
}

interface Sharer {
    suspend fun shareFile(bytes: ByteArray, fileName: String, mimeType: String): ShareResult
    fun shareText(text: String, subject: String? = null): ShareResult
    /** Hands the file to another app (view intent), e.g. Word files that have no in-app preview. */
    suspend fun openInOtherApp(bytes: ByteArray, fileName: String, mimeType: String): ShareResult
    suspend fun saveToDownloads(bytes: ByteArray, fileName: String, mimeType: String): SaveResult
    /** Deletes cached copies made for sharing. Called automatically on each share for old files; call at app start too. */
    suspend fun cleanUp()
}

interface ClipboardService {
    /**
     * Android 13+ shows its own "copied" confirmation; when this is false the screen should show a snackbar.
     */
    val showsSystemConfirmation: Boolean

    /** [sensitive] hides the content from clipboard previews (Android 13+) and keeps it local (iOS). */
    fun copy(text: String, sensitive: Boolean = false, label: String = "")
}

sealed interface OpenUrlResult {
    data object Opened : OpenUrlResult
    data object NoAppAvailable : OpenUrlResult
    /** Not an http, https, mailto or tel link. */
    data object Rejected : OpenUrlResult
}

interface UrlOpener {
    fun open(url: String): OpenUrlResult
}

/** Which links the app is willing to hand to the system. */
object UrlPolicy {
    private val allowed = setOf("http", "https", "mailto", "tel")

    fun isAllowed(url: String): Boolean {
        val scheme = url.trim().substringBefore(':', missingDelimiterValue = "").lowercase()
        return scheme in allowed && url.trim().length > scheme.length + 1
    }
}
