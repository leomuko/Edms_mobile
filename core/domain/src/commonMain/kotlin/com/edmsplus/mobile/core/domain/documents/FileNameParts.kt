package com.edmsplus.mobile.core.domain.documents

/**
 * A file name in two parts: the user edits [base], while [extension] is fixed. Without its extension nobody,
 * the app included, can tell what kind of file it is. [extension] has no dot and is empty when there is none.
 */
data class FileNameParts(val base: String, val extension: String) {
    /** The base as it will be used. An extension the user typed as well is dropped, so it is not there twice. */
    private val cleanBase: String
        get() {
            val typed = base.trim()
            val suffix = ".$extension"
            return if (extension.isNotEmpty() && typed.endsWith(suffix, ignoreCase = true)) typed.dropLast(suffix.length).trimEnd() else typed
        }

    val fullName: String get() = if (extension.isEmpty()) cleanBase else "$cleanBase.$extension"

    /** The rules of [ItemNames], applied to the whole name. Dots or an extension alone are not a name. */
    fun validate(siblings: Collection<String>): NameError? =
        if (cleanBase.all { it == '.' }) NameError.EMPTY else ItemNames.validate(fullName, siblings)

    companion object {
        private const val MAX_EXTENSION = 10

        /** Splits at the last dot. "Minutes 12.11" and "Dr. Smith" have no extension. */
        fun of(name: String): FileNameParts {
            val dot = name.lastIndexOf('.')
            val extension = name.substring(dot + 1)
            val isExtension = dot > 0 && extension.length in 1..MAX_EXTENSION &&
                extension.all(Char::isLetterOrDigit) && extension.any(Char::isLetter)
            return if (isExtension) FileNameParts(name.substring(0, dot), extension) else FileNameParts(name, "")
        }
    }
}
