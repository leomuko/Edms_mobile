package com.edmsplus.mobile.feature.messages

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.MessageId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.messages.Conversation
import com.edmsplus.mobile.core.domain.messages.ConversationKind
import com.edmsplus.mobile.core.domain.messages.ConversationRepository
import com.edmsplus.mobile.core.domain.messages.Message
import com.edmsplus.mobile.core.domain.messages.MessageStatus
import com.edmsplus.mobile.core.domain.people.Department
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.people.Role
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.session.WorkspaceRole
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

val T0: Instant = Instant.parse("2026-12-23T12:00:00Z")

object FixedClock : Clock {
    override fun now(): Instant = T0
}

fun person(no: Long, name: String) =
    Person(UserNo(no), name, "person$no@example.com", "Coordinator", "Operations", DepartmentId(1), no.toInt())

val ME = person(1, "Robin Vale")
val PRIYA = person(2, "Priya Nandakumar")
val SAM = person(3, "Sam Ferreira")

val GROUP_ID = ConversationId("group")

fun conversation(
    id: ConversationId = GROUP_ID,
    kind: ConversationKind = ConversationKind.GROUP,
    title: String = "Office move",
    unread: Int = 0,
) = Conversation(id, kind, title, listOf(ME, PRIYA), "Hello", T0, unread, false)

fun message(
    id: String,
    sender: Person = PRIYA,
    text: String = "Hello",
    status: MessageStatus = MessageStatus.READ,
    at: Instant = T0,
    deleted: Boolean = false,
) = Message(
    MessageId(id), GROUP_ID, sender, sender == ME, text, at, null, deleted, status, null, emptyList(), emptyList(),
)

class FakeConversations(
    items: List<Conversation> = listOf(conversation()),
    messages: List<Message> = emptyList(),
) : ConversationRepository {
    val conversationState = MutableStateFlow(items)
    val messageState = MutableStateFlow(messages)

    val queries = mutableListOf<String>()
    val sent = mutableListOf<Pair<String, MessageId?>>()
    val edits = mutableListOf<Pair<MessageId, String>>()
    val deletes = mutableListOf<MessageId>()
    val retried = mutableListOf<MessageId>()
    val reactions = mutableListOf<Pair<MessageId, String>>()
    val markedRead = mutableListOf<ConversationId>()
    val groups = mutableListOf<Pair<String, List<UserNo>>>()
    val left = mutableListOf<ConversationId>()
    val removed = mutableListOf<UserNo>()
    val added = mutableListOf<List<UserNo>>()
    val renamed = mutableListOf<String>()

    /** When set, every change fails with it. */
    var error: DataError? = null

    /** When set, [send] leaves the message as sending until this completes. */
    var sendGate: CompletableDeferred<Unit>? = null

    private var nextId = 100

    override fun conversations(query: String): Flow<LoadState<List<Conversation>>> {
        queries += query
        return conversationState.map { all -> LoadState.Content(all.filter { it.title.contains(query, true) }) }
    }

    override fun conversation(id: ConversationId): Flow<LoadState<Conversation>> = conversationState.map { all ->
        all.firstOrNull { it.id == id }?.let { LoadState.Content(it) } ?: LoadState.Failed(DataError.NotFound)
    }

    override fun messages(id: ConversationId): Flow<LoadState<List<Message>>> =
        messageState.map { LoadState.Content(it) }

    private fun setMessage(id: MessageId, change: (Message) -> Message) =
        messageState.update { all -> all.map { if (it.id == id) change(it) else it } }

    override suspend fun send(
        id: ConversationId,
        text: String,
        replyTo: MessageId?,
        attachments: List<FileId>,
    ): DataResult<Message> {
        sent += text to replyTo
        val rejected = error
        if (rejected is DataError.Validation) return DataResult.Failure(rejected)
        val message = message("${nextId++}", ME, text, MessageStatus.SENDING)
        messageState.update { it + message }
        sendGate?.await()
        setMessage(message.id) { it.copy(status = if (rejected == null) MessageStatus.SENT else MessageStatus.FAILED) }
        return if (rejected == null) DataResult.Success(message) else DataResult.Failure(rejected)
    }

    private fun result(change: () -> Unit): DataResult<Unit> {
        error?.let { return DataResult.Failure(it) }
        change()
        return DataResult.Success(Unit)
    }

    override suspend fun retry(conversationId: ConversationId, messageId: MessageId): DataResult<Message> {
        retried += messageId
        error?.let { return DataResult.Failure(it) }
        setMessage(messageId) { it.copy(status = MessageStatus.SENT) }
        return DataResult.Success(messageState.value.first { it.id == messageId })
    }

    override suspend fun edit(conversationId: ConversationId, messageId: MessageId, text: String) = result {
        edits += messageId to text
        setMessage(messageId) { it.copy(text = text, editedAt = T0) }
    }

    override suspend fun delete(conversationId: ConversationId, messageId: MessageId) = result {
        deletes += messageId
        setMessage(messageId) { it.copy(deleted = true, text = "") }
    }

    override suspend fun react(conversationId: ConversationId, messageId: MessageId, emoji: String) = result {
        reactions += messageId to emoji
    }

    private fun setConversation(id: ConversationId, change: (Conversation) -> Conversation) =
        conversationState.update { all -> all.map { if (it.id == id) change(it) else it } }

    override suspend fun markRead(id: ConversationId) = result {
        markedRead += id
        setConversation(id) { it.copy(unreadCount = 0) }
    }

    override suspend fun startDirect(with: UserNo): DataResult<Conversation> {
        error?.let { return DataResult.Failure(it) }
        return DataResult.Success(conversation(ConversationId("direct-${with.value}"), ConversationKind.DIRECT))
    }

    override suspend fun createGroup(name: String, members: List<UserNo>): DataResult<Conversation> {
        groups += name to members
        error?.let { return DataResult.Failure(it) }
        return DataResult.Success(conversation(ConversationId("new"), title = name))
    }

    override suspend fun rename(id: ConversationId, name: String) = result {
        renamed += name
        setConversation(id) { it.copy(title = name) }
    }

    override suspend fun setMuted(id: ConversationId, muted: Boolean) = result {
        setConversation(id) { it.copy(muted = muted) }
    }

    override suspend fun addMembers(id: ConversationId, members: List<UserNo>) = result { added += members }

    override suspend fun removeMember(id: ConversationId, member: UserNo) = result { removed += member }

    override suspend fun leave(id: ConversationId) = result {
        left += id
        conversationState.update { all -> all.filter { it.id != id } }
    }
}

class FakeDirectory(private val everyone: List<Person> = listOf(ME, PRIYA, SAM)) : DirectoryRepository {
    override fun people(query: String, departmentId: DepartmentId?): Flow<LoadState<List<Person>>> =
        flowOf(LoadState.Content(everyone.filter { it.name.contains(query, true) }))

    override fun departments(): Flow<LoadState<List<Department>>> = flowOf(LoadState.Content(emptyList()))

    override fun roles(): Flow<LoadState<List<Role>>> = flowOf(LoadState.Content(emptyList()))

    override suspend fun person(userNo: UserNo): DataResult<Person> = DataResult.Failure(DataError.NotFound)
}

class FakeSession : SessionRepository {
    override val session: StateFlow<Session> =
        MutableStateFlow(Session.Active(ME, Workspace(WorkspaceId(1), "Northwind", WorkspaceRole.NORMAL, 3)))

    override suspend fun signIn(email: String, password: String, keepSignedIn: Boolean) = unused()
    override suspend fun signInWithGoogle(keepSignedIn: Boolean) = unused()
    override suspend fun signInWithMicrosoft(keepSignedIn: Boolean) = unused()
    override suspend fun register(fullName: String, email: String, password: String) = unused()
    override suspend fun resendVerification(email: String) = unused()
    override suspend fun requestPasswordReset(email: String) = unused()
    override suspend fun selectWorkspace(id: WorkspaceId) = unused()
    override suspend fun switchWorkspace(id: WorkspaceId) = unused()
    override suspend fun signOut() = Unit
    private fun unused(): DataResult<Unit> = error("not used by messages")
}
