package com.edmsplus.mobile.core.domain.documents

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ItemNamesTest {
    private val siblings = listOf("Budgets", "Reports ")

    @Test
    fun `a good name passes and surrounding spaces are ignored`() {
        assertNull(ItemNames.validate("  FY2027  ", siblings))
        assertNull(ItemNames.validate("a".repeat(120), siblings))
    }

    @Test
    fun `empty and blank names are refused`() {
        assertEquals(NameError.EMPTY, ItemNames.validate("", siblings))
        assertEquals(NameError.EMPTY, ItemNames.validate("   ", siblings))
        for (dots in listOf(".", "..", " ... ")) assertEquals(NameError.EMPTY, ItemNames.validate(dots, siblings), dots)
    }

    @Test
    fun `too long names are refused only past 120 characters`() {
        assertEquals(NameError.TOO_LONG, ItemNames.validate("a".repeat(121), siblings))
    }

    @Test
    fun `each forbidden character is refused`() {
        for (c in "/\\:*?\"<>|") assertEquals(NameError.INVALID_CHARACTERS, ItemNames.validate("a${c}b", siblings), "char $c")
    }

    @Test
    fun `duplicates match ignoring case and trailing spaces`() {
        assertEquals(NameError.DUPLICATE, ItemNames.validate("budgets", siblings))
        assertEquals(NameError.DUPLICATE, ItemNames.validate("REPORTS", siblings))
    }

    @Test
    fun `every error has a message`() {
        NameError.entries.forEach { assertTrue(ItemNames.message(it).isNotBlank()) }
    }
}
