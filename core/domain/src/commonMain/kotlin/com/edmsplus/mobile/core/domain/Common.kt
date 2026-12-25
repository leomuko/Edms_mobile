package com.edmsplus.mobile.core.domain

import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.people.Person
import kotlin.time.Instant

/**
 * Binary content that does not depend on a platform. [Bytes] is what core:platform renderers take;
 * [Reference] is a platform URI (content://, file://) that only core:platform can open.
 */
sealed interface FileContent {
    class Bytes(val bytes: ByteArray, val mimeType: String) : FileContent {
        override fun equals(other: Any?) = other is Bytes && mimeType == other.mimeType && bytes.contentEquals(other.bytes)
        override fun hashCode() = 31 * mimeType.hashCode() + bytes.contentHashCode()
        override fun toString() = "Bytes(${bytes.size} bytes, $mimeType)"
    }

    data class Reference(val uri: String, val mimeType: String?) : FileContent
}

/** A message body split for rendering. Plain text is converted with [parseBody]. */
sealed interface BodyBlock {
    data class Paragraph(val text: String) : BodyBlock

    data class Bullets(val items: List<String>) : BodyBlock
}

/** Blank lines separate paragraphs; lines starting with "- " form a bullet list. */
fun parseBody(text: String): List<BodyBlock> {
    val blocks = mutableListOf<BodyBlock>()
    val paragraph = StringBuilder()
    val bullets = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraph.isNotBlank()) blocks += BodyBlock.Paragraph(paragraph.toString().trim())
        paragraph.clear()
    }

    fun flushBullets() {
        if (bullets.isNotEmpty()) blocks += BodyBlock.Bullets(bullets.toList())
        bullets.clear()
    }
    for (line in text.lines()) {
        val trimmed = line.trim()
        when {
            trimmed.startsWith("- ") -> {
                flushParagraph()
                bullets += trimmed.removePrefix("- ").trim()
            }
            trimmed.isEmpty() -> {
                flushParagraph()
                flushBullets()
            }
            else -> {
                flushBullets()
                if (paragraph.isNotEmpty()) paragraph.append(' ')
                paragraph.append(trimmed)
            }
        }
    }
    flushParagraph()
    flushBullets()
    return blocks
}

fun List<BodyBlock>.plainText(): String = joinToString("\n") { block ->
    when (block) {
        is BodyBlock.Paragraph -> block.text
        is BodyBlock.Bullets -> block.items.joinToString("\n") { "- $it" }
    }
}

/** A file shown as an attachment (memo, letter, workflow, message). Open it with `Preview(fileId.value)`. */
data class Attachment(val fileId: FileId, val name: String, val kind: FileKind, val sizeBytes: Long)

data class Comment(val id: CommentId, val author: Person, val text: String, val at: Instant)

/** Where tapping an item leads. Features map these to navigation keys; ids are passed as `value` strings. */
sealed interface ItemTarget {
    data class Workflow(val id: WorkflowId) : ItemTarget
    data class Memo(val id: MemoId) : ItemTarget
    data class Letter(val id: LetterId) : ItemTarget
    data class Circular(val id: CircularId) : ItemTarget
    data class Task(val id: TaskId) : ItemTarget
    data class File(val id: FileId) : ItemTarget
    data class Folder(val id: FolderId) : ItemTarget
    data class Meeting(val id: MeetingId) : ItemTarget
    data class Event(val id: EventId) : ItemTarget
    data class Conversation(val id: ConversationId) : ItemTarget
    data class WebSignIn(val id: SignInRequestId) : ItemTarget
}
