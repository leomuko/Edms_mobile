package com.edmsplus.mobile.core.domain.messages

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.MessageId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.people.Person
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

enum class ConversationKind { DIRECT, GROUP }

enum class MessageStatus { SENDING, SENT, READ, FAILED }

data class Reaction(val emoji: String, val by: List<UserNo>, val byMe: Boolean)

data class MessageQuote(val messageId: MessageId, val senderName: String, val text: String)

data class Message(
    val id: MessageId,
    val conversationId: ConversationId,
    val sender: Person,
    val fromMe: Boolean,
    /** Empty when [deleted]. */
    val text: String,
    val sentAt: Instant,
    val editedAt: Instant?,
    val deleted: Boolean,
    val status: MessageStatus,
    val replyTo: MessageQuote?,
    val reactions: List<Reaction>,
    val attachments: List<Attachment>,
)

data class Conversation(
    val id: ConversationId,
    val kind: ConversationKind,
    /** The other person's name for direct chats; the group name otherwise. */
    val title: String,
    /** All members including the user. */
    val members: List<Person>,
    val lastMessageText: String?,
    val lastActivityAt: Instant,
    val unreadCount: Int,
    val muted: Boolean,
)

interface ConversationRepository {
    /** Most recent activity first. [query] matches title and last message. */
    fun conversations(query: String = ""): Flow<LoadState<List<Conversation>>>

    fun conversation(id: ConversationId): Flow<LoadState<Conversation>>

    /** Oldest first, the whole history. */
    fun messages(id: ConversationId): Flow<LoadState<List<Message>>>

    /**
     * Sends a message. It appears as SENDING, then SENT. Text containing "fail" ends FAILED (use [retry]).
     * A simulated reply arrives a moment later; the conversation counts it unread until [markRead].
     */
    suspend fun send(id: ConversationId, text: String, replyTo: MessageId? = null, attachments: List<FileId> = emptyList()): DataResult<Message>

    suspend fun retry(conversationId: ConversationId, messageId: MessageId): DataResult<Message>

    /** Own messages only; `Forbidden` otherwise. */
    suspend fun edit(conversationId: ConversationId, messageId: MessageId, text: String): DataResult<Unit>

    suspend fun delete(conversationId: ConversationId, messageId: MessageId): DataResult<Unit>

    /** Toggles the user's reaction. */
    suspend fun react(conversationId: ConversationId, messageId: MessageId, emoji: String): DataResult<Unit>

    suspend fun markRead(id: ConversationId): DataResult<Unit>

    /** Opens the existing direct chat with the person or creates it. */
    suspend fun startDirect(with: UserNo): DataResult<Conversation>

    /** `Validation`: `name` required, `members` needs at least one other person. */
    suspend fun createGroup(name: String, members: List<UserNo>): DataResult<Conversation>

    suspend fun rename(id: ConversationId, name: String): DataResult<Unit>

    suspend fun setMuted(id: ConversationId, muted: Boolean): DataResult<Unit>

    /** Group chats only. */
    suspend fun addMembers(id: ConversationId, members: List<UserNo>): DataResult<Unit>

    suspend fun removeMember(id: ConversationId, member: UserNo): DataResult<Unit>

    /** The user leaves; the conversation disappears from the list. */
    suspend fun leave(id: ConversationId): DataResult<Unit>
}
