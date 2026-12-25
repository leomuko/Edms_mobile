package com.edmsplus.mobile.core.platform

import kotlin.test.Test
import kotlin.test.assertEquals

class FileNamesTest {
    @Test fun extensionIsLowercaseAndOptional() {
        assertEquals("pdf", FileNames.extensionOf("Report.PDF"))
        assertEquals("gz", FileNames.extensionOf("a.tar.gz"))
        assertEquals("", FileNames.extensionOf(".gitignore"))
        assertEquals("", FileNames.extensionOf("name."))
        assertEquals("", FileNames.extensionOf("README"))
    }

    @Test fun baseNameDropsOnlyTheLastExtension() {
        assertEquals("a.tar", FileNames.baseNameOf("a.tar.gz"))
        assertEquals(".gitignore", FileNames.baseNameOf(".gitignore"))
    }

    @Test fun sanitizeReplacesIllegalCharacters() {
        assertEquals("a_b_c.pdf", FileNames.sanitize("a/b:c.pdf"))
        assertEquals("file", FileNames.sanitize("  ...  "))
        assertEquals("scan", FileNames.sanitize("", fallback = "scan"))
    }

    @Test fun sanitizeCapsLengthKeepingExtension() {
        val result = FileNames.sanitize("x".repeat(300) + ".docx")
        assertEquals(120, result.length)
        assertEquals("docx", FileNames.extensionOf(result))
    }

    @Test fun uniqueNameAddsCounterBeforeExtension() {
        assertEquals("a.pdf", FileNames.uniqueName("a.pdf", emptyList()))
        assertEquals("a (1).pdf", FileNames.uniqueName("a.pdf", listOf("A.PDF")))
        assertEquals("a (2).pdf", FileNames.uniqueName("a.pdf", listOf("a.pdf", "a (1).pdf")))
        assertEquals("notes (1)", FileNames.uniqueName("notes", listOf("notes")))
    }

    @Test fun mimeTypeLookup() {
        assertEquals("application/pdf", FileNames.mimeTypeForExtension(".PDF"))
        assertEquals("application/octet-stream", FileNames.mimeTypeForExtension("xyz"))
        assertEquals("pdf", FileNames.extensionForMimeType("application/pdf"))
    }
}
