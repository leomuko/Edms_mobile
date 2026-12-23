package com.edmsplus.mobile.core.platform

/** Pure helpers for file names coming from pickers, scanners and downloads. */
object FileNames {
    private val illegal = Regex("""[\\/:*?"<>|\u0000-\u001F]""")
    private const val MAX_LENGTH = 120

    /** Replaces path separators and characters rejected by common file systems, trims dots and spaces, caps the length. */
    fun sanitize(name: String, fallback: String = "file"): String {
        val cleaned = name.replace(illegal, "_").trim().trim('.').trim()
        if (cleaned.isEmpty()) return fallback
        if (cleaned.length <= MAX_LENGTH) return cleaned
        val ext = extensionOf(cleaned)
        val keep = (MAX_LENGTH - if (ext.isEmpty()) 0 else ext.length + 1).coerceAtLeast(1)
        val base = baseNameOf(cleaned).take(keep)
        return if (ext.isEmpty()) base else "$base.$ext"
    }

    /** Lower-case extension without the dot; empty if none. ".gitignore" and "name." have none. */
    fun extensionOf(name: String): String {
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.lastIndex) return ""
        return name.substring(dot + 1).lowercase()
    }

    fun baseNameOf(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot <= 0 || dot == name.lastIndex) name else name.substring(0, dot)
    }

    /** "report.pdf" taken -> "report (1).pdf", then "report (2).pdf". Comparison ignores case. */
    fun uniqueName(name: String, taken: Collection<String>): String {
        val used = taken.mapTo(HashSet()) { it.lowercase() }
        if (name.lowercase() !in used) return name
        val ext = extensionOf(name)
        val base = baseNameOf(name)
        var n = 1
        while (true) {
            val candidate = if (ext.isEmpty()) "$base ($n)" else "$base ($n).$ext"
            if (candidate.lowercase() !in used) return candidate
            n++
        }
    }

    fun mimeTypeForExtension(extension: String): String =
        mimeByExtension[extension.lowercase().removePrefix(".")] ?: "application/octet-stream"

    fun extensionForMimeType(mimeType: String): String? =
        mimeByExtension.entries.firstOrNull { it.value == mimeType.lowercase() }?.key

    private val mimeByExtension = mapOf(
        "pdf" to "application/pdf",
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "txt" to "text/plain",
        "csv" to "text/csv",
        "json" to "application/json",
        "zip" to "application/zip",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "gif" to "image/gif",
        "webp" to "image/webp",
        "heic" to "image/heic",
    )
}
