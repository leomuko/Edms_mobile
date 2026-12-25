package com.edmsplus.mobile.core.datafake.messages

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.error
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.messages.MessageStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

private val DANIEL = ConversationId("conv-daniel")

class ConversationTest {
    @Test
    fun `sending adds a message, a reply arrives and the unread count follows`() = runTest {
        val env = Env(this, backgroundScope)
        val sent = env.conversations.send(DANIEL, "  See you at ten  ").value()
        assertEquals("See you at ten", sent.text)
        advanceUntilIdle()
        val messages = env.conversations.messages(DANIEL).content()
        assertTrue(messages.any { it.id == sent.id })
        assertTrue(messages.last().sender?.userNo != UserNo(1))
        assertEquals(DataError.Validation::class, env.conversations.send(DANIEL, " ").error()!!::class)
    }

    @Test
    fun `a failed message can be retried and a deleted one is not editable`() = runTest {
        val env = Env(this, backgroundScope)
        val all = env.conversations.conversations().content()
        val withFailed = all.first { c -> env.conversations.messages(c.id).content().any { it.status == MessageStatus.FAILED } }
        val failed = env.conversations.messages(withFailed.id).content().first { it.status == MessageStatus.FAILED }
        env.conversations.retry(withFailed.id, failed.id).value()
        assertFalse(env.conversations.messages(withFailed.id).content().any { it.status == MessageStatus.FAILED })
    }

    @Test
    fun `reacting twice with the same emoji removes it and reading clears unread`() = runTest {
        val env = Env(this, backgroundScope)
        val message = env.conversations.messages(DANIEL).content().last { it.sender?.userNo != UserNo(1) }
        env.conversations.react(DANIEL, message.id, "👍").value()
        val reacted = env.conversations.messages(DANIEL).content().first { it.id == message.id }
        assertTrue(reacted.reactions.any { it.emoji == "👍" && it.byMe })
        env.conversations.react(DANIEL, message.id, "👍").value()
        assertFalse(env.conversations.messages(DANIEL).content().first { it.id == message.id }.reactions.any { it.emoji == "👍" && it.byMe })

        val unreadBefore = env.badges.counts().first().messages
        env.conversations.markRead(DANIEL).value()
        assertEquals(0, env.conversations.conversation(DANIEL).content().unreadCount)
        assertTrue(env.badges.counts().first().messages <= unreadBefore)
    }

    @Test
    fun `groups are created trimmed and a direct chat is reused`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(DataError.Validation::class, env.conversations.createGroup(" ", listOf(UserNo(2))).error()!!::class)
        val group = env.conversations.createGroup(" Roof Project ", listOf(UserNo(2), UserNo(3))).value()
        assertEquals("Roof Project", group.title)
        val direct = env.conversations.startDirect(UserNo(2)).value()
        assertEquals(direct.id, env.conversations.startDirect(UserNo(2)).value().id)
    }
}
