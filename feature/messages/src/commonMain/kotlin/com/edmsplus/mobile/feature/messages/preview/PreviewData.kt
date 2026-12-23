package com.edmsplus.mobile.feature.messages.preview

import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.MessageId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.messages.Conversation
import com.edmsplus.mobile.core.domain.messages.ConversationKind
import com.edmsplus.mobile.core.domain.messages.Message
import com.edmsplus.mobile.core.domain.messages.MessageQuote
import com.edmsplus.mobile.core.domain.messages.MessageStatus
import com.edmsplus.mobile.core.domain.messages.Reaction
import com.edmsplus.mobile.core.domain.people.Person
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

internal object PreviewData {
    private fun person(no: Long, name: String) =
        Person(UserNo(no), name, "person$no@example.com", "Coordinator", "Operations", DepartmentId(1), no.toInt())

    val me = person(1, "Robin Vale")
    val other = person(2, "Priya Nandakumar")
    val third = person(3, "Sam Ferreira")
    val people = listOf(other, third)

    private val now = Clock.System.now()

    val group = Conversation(
        ConversationId("group"), ConversationKind.GROUP, "Office move planning and logistics",
        listOf(me, other, third), "See you at ten", now - 5.minutes, unreadCount = 3, muted = false,
    )
    val direct = Conversation(
        ConversationId("direct"), ConversationKind.DIRECT, other.name,
        listOf(me, other), "Thanks, got it.", now - 1.days, unreadCount = 0, muted = true,
    )

    private fun message(
        id: String,
        sender: Person,
        text: String,
        ago: Int,
        status: MessageStatus = MessageStatus.READ,
    ) = Message(
        MessageId(id), group.id, sender, sender == me, text, now - ago.minutes, null, false, status, null,
        emptyList(), emptyList(),
    )

    val messages = listOf(
        message("1", other, "The movers are booked for Friday.", 2000),
        message("2", third, "Great. Here is the floor plan.", 40).copy(
            attachments = listOf(Attachment(FileId("f"), "Floor plan.pdf", FileKind.PDF, 248_000)),
        ),
        message("3", me, "Looks good to me", 30).copy(
            reactions = listOf(Reaction("\uD83D\uDC4D", listOf(other.userNo, me.userNo), byMe = true)),
        ),
        message("4", other, "", 20).copy(deleted = true),
        message("5", other, "Can you bring the badge list?", 12).copy(
            replyTo = MessageQuote(MessageId("3"), me.name, "Looks good to me"),
        ),
        message("6", me, "Yes, will do", 5, MessageStatus.FAILED),
    )
}
