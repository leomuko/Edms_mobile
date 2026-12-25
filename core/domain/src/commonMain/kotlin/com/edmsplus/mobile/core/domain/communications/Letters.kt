package com.edmsplus.mobile.core.domain.communications

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.BodyBlock
import com.edmsplus.mobile.core.domain.CircularId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.LetterId
import com.edmsplus.mobile.core.domain.people.Person
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

data class Addressee(val name: String, val title: String?, val organization: String, val addressLines: List<String>)

enum class LetterDirection { IN_TRAY, OUT_TRAY }

data class Letter(
    val id: LetterId,
    val reference: String,
    val subject: String,
    val body: List<BodyBlock>,
    val preview: String,
    val direction: LetterDirection,
    /** The external sender (IN_TRAY) or the user's organisation (OUT_TRAY). */
    val from: Addressee,
    /** The addressee block printed at the top: the user's organisation (IN_TRAY) or the external party (OUT_TRAY). */
    val to: Addressee,
    /** The colleague who registered the letter. */
    val registeredBy: Person,
    val sentAt: Instant,
    val expiresAt: Instant?,
    val requiresAcknowledgement: Boolean,
    val readAt: Instant?,
    val acknowledgedAt: Instant?,
    val attachments: List<Attachment>,
    val pdfFileId: FileId,
) {
    val isUnread: Boolean get() = direction == LetterDirection.IN_TRAY && readAt == null
    val needsAction: Boolean get() = direction == LetterDirection.IN_TRAY && requiresAcknowledgement && acknowledgedAt == null
}

enum class LetterFilter { IN_TRAY, UNREAD, OUT_TRAY }

data class LetterCounts(val unread: Int, val needsAction: Int)

interface LetterRepository {
    fun letters(filter: LetterFilter, query: String = ""): Flow<LoadState<List<Letter>>>

    fun counts(): Flow<LoadState<LetterCounts>>

    fun letter(id: LetterId): Flow<LoadState<Letter>>

    suspend fun markRead(id: LetterId): DataResult<Unit>

    suspend fun markUnread(id: LetterId): DataResult<Unit>

    suspend fun acknowledge(id: LetterId): DataResult<Unit>
}

data class Circular(
    val id: CircularId,
    val reference: String,
    val subject: String,
    val body: List<BodyBlock>,
    val preview: String,
    val sender: Person,
    val sentAt: Instant,
    val expiresAt: Instant?,
    /** "Acknowledgement requested" tag. */
    val requiresAcknowledgement: Boolean,
    val readAt: Instant?,
    val acknowledgedAt: Instant?,
    val attachments: List<Attachment>,
) {
    val isUnread: Boolean get() = readAt == null
    val needsAction: Boolean get() = requiresAcknowledgement && acknowledgedAt == null
}

enum class CircularFilter { ALL, UNREAD, NEEDS_ACTION }

data class CircularCounts(val unread: Int, val needsAction: Int)

interface CircularRepository {
    fun circulars(filter: CircularFilter = CircularFilter.ALL, query: String = ""): Flow<LoadState<List<Circular>>>

    fun counts(): Flow<LoadState<CircularCounts>>

    fun circular(id: CircularId): Flow<LoadState<Circular>>

    suspend fun markRead(id: CircularId): DataResult<Unit>

    /** ASSUMPTION(api): the collection has no acknowledge endpoint for circulars. */
    suspend fun acknowledge(id: CircularId): DataResult<Unit>
}
