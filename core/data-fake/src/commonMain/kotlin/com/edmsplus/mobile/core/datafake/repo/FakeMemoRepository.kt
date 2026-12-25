package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.WorkspaceData
import com.edmsplus.mobile.core.datafake.store.person
import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.Comment
import com.edmsplus.mobile.core.domain.CommentId
import com.edmsplus.mobile.core.domain.DraftId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.communications.MemoCounts
import com.edmsplus.mobile.core.domain.communications.MemoDraft
import com.edmsplus.mobile.core.domain.communications.MemoFilter
import com.edmsplus.mobile.core.domain.communications.MemoPage
import com.edmsplus.mobile.core.domain.communications.MemoRepository
import com.edmsplus.mobile.core.domain.communications.MemoResponse
import com.edmsplus.mobile.core.domain.communications.RecipientStatus
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.documents.ItemPermissions
import com.edmsplus.mobile.core.domain.parseBody
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.plainText
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.Flow

internal class FakeMemoRepository(private val store: FakeStore) : MemoRepository {
    override fun memos(filter: MemoFilter, query: String, limit: Int): Flow<LoadState<MemoPage>> =
        store.observe(empty = MemoPage(emptyList(), 0, false)) { w ->
            val q = query.trim()
            val all = w.ws.memos.filter {
                when (filter) {
                    MemoFilter.INBOX -> !it.sentByMe
                    MemoFilter.UNREAD -> it.isUnread
                    MemoFilter.NEEDS_ACTION -> it.needsAction
                    MemoFilter.SENT -> it.sentByMe
                }
            }.filter { q.isEmpty() || it.subject.contains(q, true) || it.sender.name.contains(q, true) || it.body.plainText().contains(q, true) }
                .sortedByDescending { it.sentAt }
            MemoPage(all.take(limit), all.size, all.size > limit)
        }

    override fun counts(): Flow<LoadState<MemoCounts>> = store.observe(empty = MemoCounts(0, 0, 0)) { w ->
        MemoCounts(w.ws.memos.count { it.isUnread }, w.ws.memos.count { it.needsAction }, w.ws.drafts.count { !it.isBlank })
    }

    override fun memo(id: MemoId): Flow<LoadState<Memo>> = store.observeEntity { w -> w.ws.memos.firstOrNull { it.id == id } }

    override fun drafts(): Flow<LoadState<List<MemoDraft>>> = store.observe(empty = emptyList()) { w ->
        w.ws.drafts.filter { !it.isBlank }.sortedByDescending { it.updatedAt }
    }

    private fun edit(id: MemoId, change: (Memo) -> DataResult<Memo>): DataResult<Unit> {
        val memo = store.world.value.ws.memos.firstOrNull { it.id == id } ?: return DataResult.Failure(DataError.NotFound)
        return when (val result = change(memo)) {
            is DataResult.Failure -> result
            is DataResult.Success -> {
                store.updateWs { it.copy(memos = it.memos.map { m -> if (m.id == id) result.value else m }).withReadTarget(id) }
                DataResult.Success(Unit)
            }
        }
    }

    private fun WorkspaceData.withReadTarget(id: MemoId) = withRead(ItemTarget.Memo(id))

    override suspend fun markRead(id: MemoId): DataResult<Unit> = store.act {
        edit(id) { m -> DataResult.Success(if (m.sentByMe || m.readAt != null) m else m.copy(readAt = store.now())) }
    }

    override suspend fun markUnread(id: MemoId): DataResult<Unit> = store.act {
        val memo = store.world.value.ws.memos.firstOrNull { it.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        store.updateWs { it.copy(memos = it.memos.map { m -> if (m.id == id && !memo.sentByMe) m.copy(readAt = null) else m }) }
        DataResult.Success(Unit)
    }

    override suspend fun acknowledge(id: MemoId): DataResult<Unit> = store.act {
        edit(id) { m ->
            when {
                m.requiredResponse != RequiredResponse.ACKNOWLEDGE || m.sentByMe -> DataResult.Failure(DataError.Validation(mapOf("id" to "This memo does not ask for acknowledgement")))
                else -> DataResult.Success(m.copy(acknowledgedAt = m.acknowledgedAt ?: store.now(), readAt = m.readAt ?: store.now()))
            }
        }
    }

    override suspend fun respond(id: MemoId, text: String): DataResult<Unit> = store.act {
        edit(id) { m ->
            when {
                text.isBlank() -> DataResult.Failure(DataError.Validation(mapOf("text" to "Write your response")))
                m.requiredResponse != RequiredResponse.FEEDBACK || m.sentByMe -> DataResult.Failure(DataError.Validation(mapOf("id" to "This memo does not ask for a response")))
                else -> DataResult.Success(m.copy(response = MemoResponse(text.trim(), store.now()), readAt = m.readAt ?: store.now()))
            }
        }
    }

    override suspend fun comment(id: MemoId, text: String): DataResult<Comment> = store.act {
        val me = store.world.value.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        if (text.isBlank()) return@act DataResult.Failure(DataError.Validation(mapOf("text" to "Write a comment")))
        val comment = Comment(CommentId(store.newId("c")), me, text.trim(), store.now())
        val result = edit(id) { DataResult.Success(it.copy(comments = it.comments + comment)) }
        if (result is DataResult.Failure) result else DataResult.Success(comment)
    }

    override suspend fun saveDraft(draft: MemoDraft): DataResult<MemoDraft> = store.act {
        val saved = draft.copy(updatedAt = store.now())
        store.updateWs { it.copy(drafts = it.drafts.filter { d -> d.id != draft.id } + if (saved.isBlank) emptyList() else listOf(saved)) }
        DataResult.Success(saved)
    }

    override suspend fun draft(id: DraftId): DataResult<MemoDraft> = store.act {
        store.world.value.ws.drafts.firstOrNull { it.id == id }?.let { DataResult.Success(it) } ?: DataResult.Failure(DataError.NotFound)
    }

    override suspend fun discardDraft(id: DraftId): DataResult<Unit> = store.act {
        store.updateWs { it.copy(drafts = it.drafts.filter { d -> d.id != id }) }
        DataResult.Success(Unit)
    }

    private fun recipients(ws: WorkspaceData, draft: MemoDraft, me: Person): List<Person> =
        (draft.toPeople.mapNotNull { ws.person(it) } + ws.people.filter { it.departmentId in draft.toDepartments })
            .distinctBy { it.userNo }.filter { it.userNo != me.userNo }

    override suspend fun resolveRecipients(draft: MemoDraft): DataResult<List<Person>> = store.act {
        val w = store.world.value
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        DataResult.Success(recipients(w.ws, draft, me))
    }

    override suspend fun send(draft: MemoDraft): DataResult<Memo> = store.act {
        val w = store.world.value
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val to = recipients(w.ws, draft, me)
        val errors = buildMap {
            if (to.isEmpty()) put("to", "Choose at least one recipient")
            if (draft.subject.isBlank()) put("subject", "Enter a subject")
            if (draft.message.isBlank()) put("message", "Write a message")
            if (draft.requiredResponse != RequiredResponse.READ && draft.respondWithinHours !in 1..720) put("respondWithinHours", "Enter a number of hours from 1 to 720")
        }
        if (errors.isNotEmpty()) return@act DataResult.Failure(DataError.Validation(errors))
        val now = store.now()
        val id = MemoId(store.newId("memo"))
        val pdf = FileItem(FileId(store.newId("att")), "Memo ${id.value}.pdf", FileKind.PDF, 96_000, null, now, now, me, me, 1, ItemPermissions.Viewer)
        val memo = Memo(
            id, "MEM/${me.department.take(3).uppercase()}/2026/${w.ws.memos.size + 100}", draft.subject.trim(), parseBody(draft.message), draft.message.substringBefore('\n').take(120),
            me, to, draft.cc.filter { it != me.userNo }.mapNotNull { w.ws.person(it) }, emptyList(), now, draft.priority, draft.requiredResponse,
            draft.respondWithinHours?.takeIf { draft.requiredResponse != RequiredResponse.READ }?.let { now + it.hours },
            true, null, null, null, draft.attachments.map { Attachment(it.fileId, it.name, FileKind.fromFileName(it.name), it.sizeBytes) }, emptyList(),
            to.map { RecipientStatus(it, null, null, null) }, pdf.id,
        )
        store.updateWs { it.copy(memos = it.memos + memo, files = it.files + pdf, drafts = it.drafts.filter { d -> d.id != draft.id }) }
        DataResult.Success(memo)
    }
}
