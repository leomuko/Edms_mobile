package com.edmsplus.mobile.core.domain.communications

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.BodyBlock
import com.edmsplus.mobile.core.domain.Comment
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.DraftId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.people.Person
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/** API values: `low`, `normal`, `high`, `urgent`. */
enum class MemoPriority { LOW, NORMAL, HIGH, URGENT }

/** What the sender asks of recipients. READ needs nothing from the user. */
enum class RequiredResponse { READ, ACKNOWLEDGE, FEEDBACK }

data class MemoResponse(val text: String, val at: Instant)

/** One recipient's progress on a memo the user sent. */
data class RecipientStatus(
    val person: Person,
    val readAt: Instant?,
    val acknowledgedAt: Instant?,
    val respondedAt: Instant?,
)

data class Memo(
    val id: MemoId,
    /** For example `MEM/OPS/2026/041`. */
    val reference: String,
    val subject: String,
    val body: List<BodyBlock>,
    /** First sentence of the body, for list rows. */
    val preview: String,
    val sender: Person,
    val to: List<Person>,
    val cc: List<Person>,
    /** "Through" line of formal memos; usually empty. */
    val thru: List<Person>,
    val sentAt: Instant,
    val priority: MemoPriority,
    val requiredResponse: RequiredResponse,
    /** When the response is due; null when [requiredResponse] is READ. */
    val responseDueAt: Instant?,
    val sentByMe: Boolean,
    val readAt: Instant?,
    val acknowledgedAt: Instant?,
    val response: MemoResponse?,
    val attachments: List<Attachment>,
    val comments: List<Comment>,
    /** Only for memos sent by the user: read and acknowledgement progress per recipient. */
    val recipients: List<RecipientStatus>,
    /** The memo as a PDF; open with `Preview(pdfFileId.value)`. */
    val pdfFileId: FileId,
) {
    val isUnread: Boolean get() = !sentByMe && readAt == null

    /** The user still has to acknowledge or reply. */
    val needsAction: Boolean
        get() = !sentByMe && when (requiredResponse) {
            RequiredResponse.READ -> false
            RequiredResponse.ACKNOWLEDGE -> acknowledgedAt == null
            RequiredResponse.FEEDBACK -> response == null
        }

    val readCount: Int get() = recipients.count { it.readAt != null }
}

enum class MemoFilter { INBOX, UNREAD, NEEDS_ACTION, SENT }

/** [hasMore] is true while [total] exceeds [items]; ask again with a larger `limit`. */
data class MemoPage(val items: List<Memo>, val total: Int, val hasMore: Boolean)

data class MemoCounts(val unread: Int, val needsAction: Int, val drafts: Int)

data class DraftAttachment(val fileId: FileId, val name: String, val sizeBytes: Long)

/** A memo being written. [toDepartments] expand to all members of those departments. */
data class MemoDraft(
    val id: DraftId,
    val toPeople: List<UserNo> = emptyList(),
    val toDepartments: List<DepartmentId> = emptyList(),
    val cc: List<UserNo> = emptyList(),
    val subject: String = "",
    /** Plain text; blank lines separate paragraphs and lines starting "- " are bullets. */
    val message: String = "",
    val attachments: List<DraftAttachment> = emptyList(),
    val priority: MemoPriority = MemoPriority.NORMAL,
    val requiredResponse: RequiredResponse = RequiredResponse.READ,
    /** Required (1..720) when [requiredResponse] is not READ. */
    val respondWithinHours: Int? = null,
    val updatedAt: Instant? = null,
) {
    val isBlank: Boolean
        get() = toPeople.isEmpty() && toDepartments.isEmpty() && subject.isBlank() && message.isBlank() && attachments.isEmpty()
}

interface MemoRepository {
    /** Newest first. [query] matches subject, sender and body. Drafts are separate: see [drafts]. */
    fun memos(filter: MemoFilter, query: String = "", limit: Int = 30): Flow<LoadState<MemoPage>>

    fun counts(): Flow<LoadState<MemoCounts>>

    fun memo(id: MemoId): Flow<LoadState<Memo>>

    fun drafts(): Flow<LoadState<List<MemoDraft>>>

    /** Opening a memo calls this. Also marks the related notification read. */
    suspend fun markRead(id: MemoId): DataResult<Unit>

    suspend fun markUnread(id: MemoId): DataResult<Unit>

    /** `Validation(id)` unless the memo asks for acknowledgement. */
    suspend fun acknowledge(id: MemoId): DataResult<Unit>

    /** Feedback memos only; `Validation(text)` when blank. */
    suspend fun respond(id: MemoId, text: String): DataResult<Unit>

    suspend fun comment(id: MemoId, text: String): DataResult<Comment>

    /** Creates or updates by id (autosave). A blank draft is not stored. */
    suspend fun saveDraft(draft: MemoDraft): DataResult<MemoDraft>

    suspend fun draft(id: DraftId): DataResult<MemoDraft>

    suspend fun discardDraft(id: DraftId): DataResult<Unit>

    /** People the memo would reach, for "Send to 12 people?". Departments are expanded; duplicates and the sender removed. */
    suspend fun resolveRecipients(draft: MemoDraft): DataResult<List<Person>>

    /** Validates (`to`, `subject`, `message`, `respondWithinHours`), sends, deletes the draft. */
    suspend fun send(draft: MemoDraft): DataResult<Memo>
}
