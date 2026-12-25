package com.edmsplus.mobile.core.datafake.store

import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.plainText
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

/**
 * The "View as PDF" document of a memo, written from the memo itself. A plain text-only PDF with the
 * built-in Helvetica font, so it needs nothing from the platform. Characters outside Latin-1 become "?".
 */
internal object MemoPdf {
    private const val LINE_LENGTH = 80
    private const val LINES_PER_PAGE = 46

    fun content(memo: Memo): FileContent.Bytes {
        val sent = memo.sentAt.toLocalDateTime(TimeZone.currentSystemDefault())
        val date = "${sent.day}/${sent.month.number}/${sent.year}"
        val text = listOf(
            memo.reference,
            memo.subject,
            "",
            "From: ${memo.sender.name}, ${memo.sender.department}",
            "Date: $date",
            "",
            memo.body.plainText(),
        ).joinToString("\n")
        return FileContent.Bytes(document(text.split('\n').flatMap(::wrap).chunked(LINES_PER_PAGE)), "application/pdf")
    }

    private fun wrap(paragraph: String): List<String> {
        val lines = mutableListOf("")
        paragraph.split(' ').flatMap { it.chunked(LINE_LENGTH).ifEmpty { listOf("") } }.forEach { word ->
            val joined = if (lines.last().isEmpty()) word else "${lines.last()} $word"
            if (joined.length <= LINE_LENGTH) lines[lines.lastIndex] = joined else lines += word
        }
        return lines
    }

    /** Objects 1 to 3 are the catalog, the page list and the font; each page then takes two. */
    private fun document(pages: List<List<String>>): ByteArray {
        val objects = mutableListOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [${pages.indices.joinToString(" ") { "${4 + it * 2} 0 R" }}] /Count ${pages.size} >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>",
        )
        pages.forEachIndexed { index, lines ->
            val stream = "BT /F1 11 Tf 16 TL 56 786 Td\n" + lines.joinToString("") { "(${escape(it)}) Tj T*\n" } + "ET"
            objects += "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 3 0 R >> >> /Contents ${5 + index * 2} 0 R >>"
            objects += "<< /Length ${stream.length} >>\nstream\n$stream\nendstream"
        }
        // Every character is one byte, so lengths of the text are offsets in the file.
        val out = StringBuilder("%PDF-1.4\n")
        val offsets = objects.mapIndexed { index, body ->
            out.length.also { out.append("${index + 1} 0 obj\n$body\nendobj\n") }
        }
        val xref = out.length
        out.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { out.append("${it.toString().padStart(10, '0')} 00000 n \n") }
        out.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        return ByteArray(out.length) { out[it].code.toByte() }
    }

    private fun escape(line: String): String = buildString {
        line.forEach { char ->
            when (char) {
                '\\', '(', ')' -> append('\\').append(char)
                '‘', '’' -> append('\'')
                '“', '”' -> append('"')
                '–', '—' -> append('-')
                in ' '..'~', in ' '..'ÿ' -> append(char)
                else -> append('?')
            }
        }
    }
}
