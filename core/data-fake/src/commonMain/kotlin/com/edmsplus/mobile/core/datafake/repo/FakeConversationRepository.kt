package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.WorkspaceData
import com.edmsplus.mobile.core.datafake.store.file
import com.edmsplus.mobile.core.datafake.store.person
import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.MessageId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.messages.Conversation
import com.edmsplus.mobile.core.domain.messages.ConversationKind
import com.edmsplus.mobile.core.domain.messages.ConversationRepository
import com.edmsplus.mobile.core.domain.messages.Message
import com.edmsplus.mobile.core.domain.messages.MessageQuote
import com.edmsplus.mobile.core.domain.messages.MessageStatus
import com.edmsplus.mobile.core.domain.messages.Reaction
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

internal class FakeConversationRepository(private val store: FakeStore) : ConversationRepository {
    private var replyCounter = 0
    private val replies = listOf("Thanks, got it.", "On it.", "Sounds good, let's do that.", "Can we talk about this tomorrow?", "\uD83D\uDC4D", "I'll check and come back to you.")

    /** The stored conversation with its last message and time filled in from the messages. */
    private fun WorkspaceData.view(c: Conversation): Conversation {
        val last = messages.filter { it.conversationId == c.id }.maxByOrNull { it.sentAt }
        return if (last == null) c else c.copy(lastMessageText = if (last.deleted) "Message deleted" else last.text, lastActivityAt = last.sentAt)
    }

    override fun conversations(query: String): Flow<LoadState<List<Conversation>>> = store.observe(empty = emptyList()) { w ->
        val q = query.trim()
        w.ws.conversations.map { w.ws.view(it) }
            .filter { q.isEmpty() || it.title.contains(q, true) || it.lastMessageText?.contains(q, true) == true }
            .sortedByDescending { it.lastActivityAt }
    }

    override fun conversation(id: ConversationId): Flow<LoadState<Conversation>> = store.observeEntity { w -> w.ws.conversations.firstOrNull { it.id == id }?.let { w.ws.view(it) } }

    override fun messages(id: ConversationId): Flow<LoadState<List<Message>>> = store.observeEntity { w ->
        if (w.ws.conversations.none { it.id == id }) null else w.ws.messages.filter { it.conversationId == id }.sortedBy { it.sentAt }
    }

    private fun setMessage(id: MessageId, change: (Message) -> Message) =
        store.updateWs { it.copy(messages = it.messages.map { m -> if (m.id == id) change(m) else m }) }

    override suspend fun send(id: ConversationId, text: String, replyTo: MessageId?, attachments: List<FileId>): DataResult<Message> {
        val w = store.world.value
        val me = w.me ?: return DataResult.Failure(DataError.Unauthorized)
        val conversation = w.ws.conversations.firstOrNull { it.id == id } ?: return DataResult.Failure(DataError.NotFound)
        if (text.isBlank() && attachments.isEmpty()) return DataResult.Failure(DataError.Validation(mapOf("text" to "Write a message")))
        val quote = replyTo?.let { r -> w.ws.messages.firstOrNull { it.id == r }?.let { MessageQuote(it.id, it.sender.name, it.text) } }
        val files = attachments.mapNotNull { fid -> w.ws.file(fid)?.let { Attachment(it.id, it.name, it.kind, it.sizeBytes) } }
        val message = Message(MessageId(store.newId("msg")), id, me, true, text.trim(), store.now(), null, false, MessageStatus.SENDING, quote, emptyList(), files)
        store.updateWs { it.copy(messages = it.messages + message) }
        val error = store.gate()
        if (error != null) {
            setMessage(message.id) { it.copy(status = MessageStatus.FAILED) }
            return DataResult.Failure(error)
        }
        if (text.contains("fail", ignoreCase = true)) {
            setMessage(message.id) { it.copy(status = MessageStatus.FAILED) }
            return DataResult.Failure(DataError.Offline)
        }
        val sent = message.copy(status = MessageStatus.SENT)
        setMessage(message.id) { sent }
        simulateReply(conversation)
        return DataResult.Success(sent)
    }

    private fun simulateReply(conversation: Conversation) {
        store.scope.launch {
            delay(store.config.chatReplyDelay)
            val ws = store.world.value.ws
            val current = ws.conversations.firstOrNull { it.id == conversation.id } ?: return@launch
            val others = current.members.filter { it.userNo != store.world.value.me?.userNo }
            if (others.isEmpty()) return@launch
            val sender = others[replyCounter % others.size]
            val reply = Message(MessageId(store.newId("msg")), current.id, sender, false, replies[replyCounter++ % replies.size], store.now(), null, false, MessageStatus.READ, null, emptyList(), emptyList())
            store.updateWs {
                it.copy(
                    messages = it.messages.map { m -> if (m.conversationId == current.id && m.fromMe && m.status == MessageStatus.SENT) m.copy(status = MessageStatus.READ) else m } + reply,
                    conversations = it.conversations.map { c -> if (c.id == current.id) c.copy(unreadCount = c.unreadCount + 1) else c },
                )
            }
        }
    }

    override suspend fun retry(conversationId: ConversationId, messageId: MessageId): DataResult<Message> = store.act {
        val message = store.world.value.ws.messages.firstOrNull { it.id == messageId && it.conversationId == conversationId } ?: return@act DataResult.Failure(DataError.NotFound)
        if (message.status != MessageStatus.FAILED || !message.fromMe) return@act DataResult.Failure(DataError.Conflict)
        val sent = message.copy(status = MessageStatus.SENT, sentAt = store.now())
        setMessage(messageId) { sent }
        DataResult.Success(sent)
    }

    override suspend fun edit(conversationId: ConversationId, messageId: MessageId, text: String): DataResult<Unit> = store.act {
        val message = store.world.value.ws.messages.firstOrNull { it.id == messageId && it.conversationId == conversationId } ?: return@act DataResult.Failure(DataError.NotFound)
        if (!message.fromMe || message.deleted) return@act DataResult.Failure(DataError.Forbidden)
        if (text.isBlank()) return@act DataResult.Failure(DataError.Validation(mapOf("text" to "Write a message")))
        setMessage(messageId) { it.copy(text = text.trim(), editedAt = store.now()) }
        DataResult.Success(Unit)
    }

    override suspend fun delete(conversationId: ConversationId, messageId: MessageId): DataResult<Unit> = store.act {
        val message = store.world.value.ws.messages.firstOrNull { it.id == messageId && it.conversationId == conversationId } ?: return@act DataResult.Failure(DataError.NotFound)
        if (!message.fromMe) return@act DataResult.Failure(DataError.Forbidden)
        setMessage(messageId) { it.copy(deleted = true, text = "", reactions = emptyList(), attachments = emptyList()) }
        DataResult.Success(Unit)
    }

    override suspend fun react(conversationId: ConversationId, messageId: MessageId, emoji: String): DataResult<Unit> = store.act {
        val me = store.world.value.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val message = store.world.value.ws.messages.firstOrNull { it.id == messageId && it.conversationId == conversationId } ?: return@act DataResult.Failure(DataError.NotFound)
        val existing = message.reactions.firstOrNull { it.emoji == emoji }
        val updated = when {
            existing == null -> message.reactions + Reaction(emoji, listOf(me.userNo), true)
            existing.byMe -> message.reactions.mapNotNull { r ->
                if (r.emoji != emoji) r else r.copy(by = r.by - me.userNo, byMe = false).takeIf { it.by.isNotEmpty() }
            }
            else -> message.reactions.map { r -> if (r.emoji == emoji) r.copy(by = r.by + me.userNo, byMe = true) else r }
        }
        setMessage(messageId) { it.copy(reactions = updated) }
        DataResult.Success(Unit)
    }

    private fun editConversation(id: ConversationId, change: (Conversation) -> Conversation): DataResult<Unit> {
        if (store.world.value.ws.conversations.none { it.id == id }) return DataResult.Failure(DataError.NotFound)
        store.updateWs { it.copy(conversations = it.conversations.map { c -> if (c.id == id) change(c) else c }) }
        return DataResult.Success(Unit)
    }

    override suspend fun markRead(id: ConversationId): DataResult<Unit> = store.act { editConversation(id) { it.copy(unreadCount = 0) } }

    override suspend fun startDirect(with: UserNo): DataResult<Conversation> = store.act {
        val w = store.world.value
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val other = w.ws.person(with) ?: return@act DataResult.Failure(DataError.NotFound)
        w.ws.conversations.firstOrNull { c -> c.kind == ConversationKind.DIRECT && c.members.any { it.userNo == with } }?.let { return@act DataResult.Success(w.ws.view(it)) }
        val conversation = Conversation(ConversationId(store.newId("conv")), ConversationKind.DIRECT, other.name, listOf(me, other), null, store.now(), 0, false)
        store.updateWs { it.copy(conversations = it.conversations + conversation) }
        DataResult.Success(conversation)
    }

    override suspend fun createGroup(name: String, members: List<UserNo>): DataResult<Conversation> = store.act {
        val w = store.world.value
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val people = members.distinct().filter { it != me.userNo }.mapNotNull { w.ws.person(it) }
        val errors = buildMap {
            if (name.isBlank()) put("name", "Name the group")
            if (people.isEmpty()) put("members", "Add at least one other person")
        }
        if (errors.isNotEmpty()) return@act DataResult.Failure(DataError.Validation(errors))
        val conversation = Conversation(ConversationId(store.newId("conv")), ConversationKind.GROUP, name.trim(), listOf(me) + people, null, store.now(), 0, false)
        store.updateWs { it.copy(conversations = it.conversations + conversation) }
        DataResult.Success(conversation)
    }

    private fun groupOnly(id: ConversationId, change: (Conversation) -> Conversation): DataResult<Unit> {
        val c = store.world.value.ws.conversations.firstOrNull { it.id == id } ?: return DataResult.Failure(DataError.NotFound)
        if (c.kind != ConversationKind.GROUP) return DataResult.Failure(DataError.Forbidden)
        return editConversation(id, change)
    }

    override suspend fun rename(id: ConversationId, name: String): DataResult<Unit> = store.act {
        if (name.isBlank()) DataResult.Failure(DataError.Validation(mapOf("name" to "Name the group"))) else groupOnly(id) { it.copy(title = name.trim()) }
    }

    override suspend fun setMuted(id: ConversationId, muted: Boolean): DataResult<Unit> = store.act { editConversation(id) { it.copy(muted = muted) } }

    override suspend fun addMembers(id: ConversationId, members: List<UserNo>): DataResult<Unit> = store.act {
        val ws = store.world.value.ws
        val added = members.mapNotNull { ws.person(it) }
        groupOnly(id) { c -> c.copy(members = c.members + added.filter { p -> c.members.none { it.userNo == p.userNo } }) }
    }

    override suspend fun removeMember(id: ConversationId, member: UserNo): DataResult<Unit> = store.act {
        if (member == store.world.value.me?.userNo) return@act DataResult.Failure(DataError.Validation(mapOf("member" to "Use leave to remove yourself")))
        groupOnly(id) { c -> c.copy(members = c.members.filter { it.userNo != member }) }
    }

    override suspend fun leave(id: ConversationId): DataResult<Unit> = store.act {
        if (store.world.value.ws.conversations.none { it.id == id }) return@act DataResult.Failure(DataError.NotFound)
        store.updateWs { it.copy(conversations = it.conversations.filter { c -> c.id != id }, messages = it.messages.filter { m -> m.conversationId != id }) }
        DataResult.Success(Unit)
    }
}
