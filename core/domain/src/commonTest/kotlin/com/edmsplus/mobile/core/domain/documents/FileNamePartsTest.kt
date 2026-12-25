package com.edmsplus.mobile.core.domain.documents

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FileNamePartsTest {
    @Test
    fun `a name splits at its last dot and joins back as it was`() {
        assertEquals(FileNameParts("report.final", "PDF"), FileNameParts.of("report.final.PDF"))
        for (name in listOf("report.pdf", "clip.mp4", "notes", "Minutes 12.11")) assertEquals(name, FileNameParts.of(name).fullName)
    }

    @Test
    fun `dates titles and hidden files are not extensions`() {
        for (name in listOf("Minutes 12.11", "Dr. Smith", ".gitignore", "name.", "")) assertEquals("", FileNameParts.of(name).extension, name)
    }

    @Test
    fun `the extension stays whatever is typed`() {
        assertEquals("Lease.pdf", FileNameParts("Lease", "pdf").fullName)
        assertEquals("Lease.pdf", FileNameParts(" Lease.PDF ", "pdf").fullName)
        assertEquals("Lease.docx.pdf", FileNameParts("Lease.docx", "pdf").fullName)
    }

    @Test
    fun `an extension alone is not a name`() {
        assertEquals(NameError.EMPTY, FileNameParts(" ", "pdf").validate(emptyList()))
        assertEquals(NameError.EMPTY, FileNameParts(".pdf", "pdf").validate(emptyList()))
        assertEquals(NameError.EMPTY, FileNameParts("..", "pdf").validate(emptyList()))
    }

    @Test
    fun `the whole name is checked`() {
        assertEquals(NameError.DUPLICATE, FileNameParts("plan", "pdf").validate(listOf("Plan.pdf")))
        assertNull(FileNameParts("plan", "pdf").validate(listOf("Plan.docx")))
        assertEquals(NameError.TOO_LONG, FileNameParts("a".repeat(118), "pdf").validate(emptyList()))
        assertNull(FileNameParts("a".repeat(116), "pdf").validate(emptyList()))
    }
}
