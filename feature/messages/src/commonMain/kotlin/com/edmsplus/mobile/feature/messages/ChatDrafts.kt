package com.edmsplus.mobile.feature.messages

import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.core.domain.session.SessionOwner

/** Unsent composer text, kept until the person signs out or changes workspace so leaving a chat does not lose it. */
class ChatDrafts : SessionBound {
    private val drafts = mutableMapOf<ConversationId, String>()

    operator fun get(id: ConversationId): String = drafts[id].orEmpty()

    operator fun set(id: ConversationId, text: String) {
        if (text.isEmpty()) drafts.remove(id) else drafts[id] = text
    }

    override fun onOwnerChanged(from: SessionOwner?, to: SessionOwner?) = drafts.clear()
}
