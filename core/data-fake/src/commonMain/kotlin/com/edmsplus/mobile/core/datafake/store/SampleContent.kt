package com.edmsplus.mobile.core.datafake.store

import com.edmsplus.mobile.core.datafake.SampleAssets
import com.edmsplus.mobile.core.datafake.seed.SeedDocuments
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.FileKind

/** Which sample file stands in for each file. Only a few files have searchable text. */
internal object SampleContent {
    private val policyWords = listOf("policy", "handbook", "conduct")

    private fun isPolicy(file: FileItem) = file.kind == FileKind.PDF && policyWords.any { file.name.contains(it, ignoreCase = true) }

    /** Agreements get the six-page file, so signing on a later page can be tried. */
    private fun isAgreement(file: FileItem) = file.name.contains("Agreement")

    private fun isLetter(file: FileItem) =
        file.kind == FileKind.PDF && (file.id.value == SeedDocuments.LETTER_FILE || file.name.contains("Letter", ignoreCase = true) || file.name.contains("Grant Report"))

    fun mimeType(kind: FileKind) = when (kind) {
        FileKind.PDF -> "application/pdf"
        FileKind.IMAGE -> "image/png"
        FileKind.TEXT -> "text/plain"
        FileKind.WORD -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        FileKind.EXCEL -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        FileKind.POWERPOINT -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        FileKind.ARCHIVE -> "application/zip"
        FileKind.OTHER -> "application/octet-stream"
    }

    fun bytes(file: FileItem, uploaded: FileContent.Bytes?): FileContent.Bytes {
        if (uploaded != null) return uploaded
        val data = when (file.kind) {
            FileKind.PDF -> if (isPolicy(file) || isAgreement(file)) SampleAssets.policyPdf else SampleAssets.letterPdf
            FileKind.IMAGE -> if (file.name.contains("Chart")) SampleAssets.chartPng else SampleAssets.sitePng
            FileKind.TEXT -> SampleAssets.notesText.encodeToByteArray()
            else -> "Invented sample content for ${file.name}".encodeToByteArray()
        }
        return FileContent.Bytes(data, mimeType(file.kind))
    }

    /** Text per page for search; empty when the file is not searchable. */
    fun pages(file: FileItem): List<String> = when {
        isPolicy(file) -> SampleAssets.policyPageText
        isLetter(file) -> listOf(SampleAssets.letterText)
        file.kind == FileKind.TEXT -> listOf(SampleAssets.notesText.replace('\n', ' '))
        else -> emptyList()
    }
}
