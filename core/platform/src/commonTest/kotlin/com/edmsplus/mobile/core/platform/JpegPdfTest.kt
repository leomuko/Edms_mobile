package com.edmsplus.mobile.core.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JpegPdfTest {
    /** Just enough of a JPEG: start, an application block to skip, and the frame header. */
    private fun jpeg(width: Int, height: Int, channels: Int = 3) = listOf(
        0xFF, 0xD8, 0xFF, 0xE0, 0, 4, 1, 2,
        0xFF, 0xC0, 0, 17, 8, height shr 8, height and 0xFF, width shr 8, width and 0xFF, channels, 0, 0,
    ).map { it.toByte() }.toByteArray()

    private fun pdf(vararg jpegs: ByteArray) =
        JpegPdf.write(jpegs.map { JpegPdf.Page(it, checkNotNull(JpegInfo.of(it))) }).map { (it.toInt() and 0xFF).toChar() }.joinToString("")

    @Test
    fun theHeaderGivesSizeAndColours() {
        assertEquals(JpegInfo(1240, 1654, 3), JpegInfo.of(jpeg(1240, 1654)))
        assertEquals(1, JpegInfo.of(jpeg(10, 10, channels = 1))?.channels)
    }

    @Test
    fun otherOrBrokenImagesAreNotAccepted() {
        assertNull(JpegInfo.of(byteArrayOf(1, 2, 3, 4, 5)))
        assertNull(JpegInfo.of(jpeg(10, 10).copyOf(9)))
        assertNull(JpegInfo.of(ByteArray(0)))
    }

    @Test
    fun everyImageGetsAPageInItsOwnShape() {
        val text = pdf(jpeg(100, 200), jpeg(200, 100, channels = 1))
        assertTrue("/Count 2 /Kids [3 0 R 6 0 R]" in text)
        assertTrue("/MediaBox [0 0 595 1190]" in text)
        assertTrue("/MediaBox [0 0 595 297]" in text)
        assertTrue("/DeviceRGB" in text && "/DeviceGray" in text)
    }

    @Test
    fun theIndexPointsAtEveryObject() {
        val text = pdf(jpeg(100, 200), jpeg(200, 100))
        val xref = text.substringAfter("startxref\n").substringBefore("\n").toInt()
        assertTrue(text.startsWith("xref\n0 9\n", xref))
        val offsets = text.substring(xref).lines().filter { it.endsWith(" n ") }.map { it.take(10).toInt() }
        assertEquals(8, offsets.size)
        offsets.forEachIndexed { index, offset -> assertTrue(text.startsWith("${index + 1} 0 obj\n", offset)) }
    }
}
