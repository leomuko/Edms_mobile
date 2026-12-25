package com.edmsplus.mobile.core.platform

/** Size and colour channels of a JPEG, read from its header. */
internal data class JpegInfo(val width: Int, val height: Int, val channels: Int) {
    companion object {
        /** Null when [bytes] is not a JPEG, or ends before its frame header. */
        fun of(bytes: ByteArray): JpegInfo? {
            fun byte(at: Int) = bytes[at].toInt() and 0xFF
            fun short(at: Int) = (byte(at) shl 8) or byte(at + 1)
            if (bytes.size < 4 || short(0) != 0xFFD8) return null
            var at = 2
            while (at + 9 < bytes.size && byte(at) == 0xFF) {
                val marker = byte(at + 1)
                // C0 to CF are frame headers, except the tables and arithmetic settings C4, C8 and CC.
                if (marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC) {
                    return JpegInfo(width = short(at + 7), height = short(at + 5), channels = byte(at + 9))
                }
                at += 2 + short(at + 2)
            }
            return null
        }
    }
}

/**
 * Writes a PDF with one JPEG per page. The JPEGs go in as they are, so the file is about the size of its
 * photos. The platform writers store pages uncompressed, which runs out of memory on a long scan.
 */
internal object JpegPdf {
    /** A4 width in points; the page height follows each image so nothing is cropped or letterboxed. */
    private const val PAGE_WIDTH_PT = 595

    class Page(val jpeg: ByteArray, val info: JpegInfo)

    fun write(pages: List<Page>): ByteArray {
        val parts = Parts()
        parts.text("%PDF-1.4\n")
        parts.obj(1, "<< /Type /Catalog /Pages 2 0 R >>")
        parts.obj(2, "<< /Type /Pages /Count ${pages.size} /Kids [${pages.indices.joinToString(" ") { "${pageId(it)} 0 R" }}] >>")
        pages.forEachIndexed { index, page -> parts.page(pageId(index), page) }
        val xref = parts.length
        parts.text("xref\n0 ${parts.offsets.size + 1}\n0000000000 65535 f \n")
        parts.offsets.forEach { parts.text("${it.toString().padStart(10, '0')} 00000 n \n") }
        parts.text("trailer\n<< /Size ${parts.offsets.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        return parts.join()
    }

    /** Each page takes three objects: the page, its drawing commands and its image. */
    private fun pageId(index: Int) = 3 + index * 3

    private fun Parts.page(id: Int, page: Page) {
        val info = page.info
        val height = (PAGE_WIDTH_PT.toLong() * info.height / info.width).toInt().coerceAtLeast(1)
        val draw = "q $PAGE_WIDTH_PT 0 0 $height 0 0 cm /Im Do Q"
        val colours = if (info.channels == 1) "/DeviceGray" else "/DeviceRGB"
        obj(
            id,
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PAGE_WIDTH_PT $height] " +
                "/Resources << /XObject << /Im ${id + 2} 0 R >> >> /Contents ${id + 1} 0 R >>",
        )
        obj(id + 1, "<< /Length ${draw.length} >>", draw.encodeToByteArray())
        obj(
            id + 2,
            "<< /Type /XObject /Subtype /Image /Width ${info.width} /Height ${info.height} /ColorSpace $colours " +
                "/BitsPerComponent 8 /Filter /DCTDecode /Length ${page.jpeg.size} >>",
            page.jpeg,
        )
    }

    /** Collects the pieces and joins them once, so the images are copied a single time. */
    private class Parts {
        private val parts = mutableListOf<ByteArray>()
        val offsets = mutableListOf<Int>()
        var length = 0
            private set

        private fun add(bytes: ByteArray) {
            parts += bytes
            length += bytes.size
        }

        fun text(text: String) = add(text.encodeToByteArray())

        /** Objects must be added in order of [id]: the file's index relies on it. */
        fun obj(id: Int, dictionary: String, stream: ByteArray? = null) {
            check(id == offsets.size + 1) { "Object $id out of order" }
            offsets += length
            text("$id 0 obj\n$dictionary\n")
            if (stream != null) {
                text("stream\n")
                add(stream)
                text("\nendstream\n")
            }
            text("endobj\n")
        }

        fun join(): ByteArray {
            val out = ByteArray(length)
            var at = 0
            parts.forEach {
                it.copyInto(out, at)
                at += it.size
            }
            return out
        }
    }
}
