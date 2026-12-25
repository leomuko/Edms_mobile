package com.edmsplus.mobile.core.domain.workflows

import com.edmsplus.mobile.core.domain.UserNo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StageDecisionTest {
    private val me = UserNo(1)

    @Test
    fun `approve is always valid`() {
        assertTrue(StageDecision.Approve().validate(1, me).isEmpty())
    }

    @Test
    fun `reject needs a comment`() {
        assertEquals(setOf("comment"), StageDecision.Reject(" ").validate(2, me).keys)
        assertTrue(StageDecision.Reject("No budget").validate(2, me).isEmpty())
    }

    @Test
    fun `send back must go to an earlier existing stage with a comment`() {
        assertEquals(setOf("toStage"), StageDecision.SendBack(0, "x").validate(3, me).keys)
        assertEquals(setOf("toStage"), StageDecision.SendBack(3, "x").validate(3, me).keys)
        assertEquals(setOf("toStage"), StageDecision.SendBack(1, "x").validate(1, me).keys)
        assertEquals(setOf("comment"), StageDecision.SendBack(2, "").validate(3, me).keys)
        assertEquals(setOf("toStage", "comment"), StageDecision.SendBack(5, "").validate(3, me).keys)
        assertTrue(StageDecision.SendBack(2, "Fix the table").validate(3, me).isEmpty())
    }

    @Test
    fun `delegating to yourself is refused`() {
        assertEquals(setOf("to"), StageDecision.Delegate(me).validate(2, me).keys)
        assertTrue(StageDecision.Delegate(UserNo(2)).validate(2, me).isEmpty())
    }

    @Test
    fun `signature placement must stay on the page`() {
        assertTrue(SignaturePlacement(1, 0.1f, 0.1f, 0.3f, 0.1f).isValid)
        assertTrue(!SignaturePlacement(0, 0.1f, 0.1f, 0.3f, 0.1f).isValid)
        assertTrue(!SignaturePlacement(1, 0.8f, 0.1f, 0.3f, 0.1f).isValid)
        assertTrue(!SignaturePlacement(1, 0.1f, 0.1f, 0f, 0.1f).isValid)
        assertTrue(!SignaturePlacement(1, -0.1f, 0.1f, 0.3f, 0.1f).isValid)
    }
}
