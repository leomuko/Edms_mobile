package com.edmsplus.mobile.feature.messages

import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.session.SessionBound
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.koin.dsl.koinApplication

class ChatDraftsTest {
    private val chat = ConversationId("conv-1")
    private val drafts = ChatDrafts()

    @Test
    fun keepsADraftUntilItIsEmptied() {
        drafts[chat] = "Can you check the"
        assertEquals("Can you check the", drafts[chat])
        drafts[chat] = ""
        assertEquals("", drafts[chat])
    }

    @Test
    fun dropsEverythingWhenTheOwnerChanges() {
        drafts[chat] = "Private"
        drafts.onOwnerChanged(from = null, to = null)
        assertEquals("", drafts[chat])
    }

    @Test
    fun theShellCanReachTheDrafts() {
        val koin = koinApplication { modules(messagesModule) }.koin
        assertTrue(koin.get<ChatDrafts>() in koin.getAll<SessionBound>())
    }
}
