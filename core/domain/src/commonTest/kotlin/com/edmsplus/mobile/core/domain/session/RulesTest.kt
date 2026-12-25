package com.edmsplus.mobile.core.domain.session

import com.edmsplus.mobile.core.domain.BodyBlock
import com.edmsplus.mobile.core.domain.parseBody
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RulesTest {
    @Test
    fun `e-mail rules`() {
        assertTrue(EmailRules.isValid("amara.okello@example.com"))
        assertTrue(EmailRules.isValid("  a@b.co "))
        for (bad in listOf("", "a", "a@", "@b.com", "a@b", "a@b.", "a@.com", "a b@c.com", "a@@b.com")) assertFalse(EmailRules.isValid(bad), bad)
    }

    @Test
    fun `password checklist updates per rule`() {
        assertEquals(PasswordRules(false, false, true), PasswordRules.evaluate("abc"))
        assertEquals(PasswordRules(true, false, true), PasswordRules.evaluate("abcdefgh"))
        assertEquals(PasswordRules(true, true, false), PasswordRules.evaluate("12345678"))
        assertTrue(PasswordRules.evaluate("abcdefg1").satisfied)
        assertFalse(PasswordRules.evaluate("abcdef1").satisfied)
    }

    @Test
    fun `body text splits into paragraphs and bullet lists`() {
        val blocks = parseBody("First line\ncontinues\n\n- one\n- two\n\nLast")
        assertEquals(
            listOf(BodyBlock.Paragraph("First line continues"), BodyBlock.Bullets(listOf("one", "two")), BodyBlock.Paragraph("Last")),
            blocks,
        )
        assertTrue(parseBody("  \n ").isEmpty())
    }
}
