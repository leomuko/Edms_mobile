package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TextFieldsTest {
    @Test
    fun textFilledInFromOutsidePutsTheCursorAtItsEnd() {
        assertEquals(TextRange(5), TextFieldValue("").withText("Hello").selection)
    }

    @Test
    fun aCorrectionWhileEditingInTheMiddleKeepsTheCursor() {
        val editing = TextFieldValue("nwh4-7qk2", TextRange(3))
        assertEquals(TextFieldValue("NWH4-7QK2", TextRange(3)), editing.withText("NWH4-7QK2"))
    }

    @Test
    fun theCursorStaysInsideShorterText() {
        assertEquals(TextRange(2), TextFieldValue("abcdef", TextRange(4)).withText("ab").selection)
    }

    @Test
    fun theLimitStopsTypingButNotDeleting() {
        assertTrue(fitsLimit(newLength = 120, currentLength = 119, maxLength = 120))
        assertFalse(fitsLimit(newLength = 121, currentLength = 120, maxLength = 120))
        assertTrue(fitsLimit(newLength = 127, currentLength = 128, maxLength = 120))
        assertTrue(fitsLimit(newLength = 5000, currentLength = 1, maxLength = null))
    }
}
