package com.edmsplus.mobile.feature.inbox.memos.compose

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.domain.DraftId
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.communications.MemoDraft
import com.edmsplus.mobile.core.domain.communications.MemoRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The one place that writes a draft. Saving, discarding and sending take turns, so a late autosave can never
 * bring back a draft that was sent or discarded.
 */
internal class DraftSaver(private val memos: MemoRepository, private val id: DraftId) {
    private val lock = Mutex()
    private var stored: MemoDraft? = null
    private var closed = false

    val hasStoredDraft: Boolean get() = stored != null

    fun restored(draft: MemoDraft) {
        stored = draft
    }

    /** Stores [draft] unless nothing changed. Returns the error when it could not be stored. */
    suspend fun save(draft: MemoDraft, onStatus: (SaveStatus) -> Unit): DataError? = lock.withLock {
        if (closed || draft.sameContentAs(stored)) return null
        if (draft.isBlank) {
            // Everything was deleted: the earlier version must not linger in Drafts.
            if (stored != null) memos.discardDraft(id)
            stored = null
            onStatus(SaveStatus.Idle)
            return null
        }
        onStatus(SaveStatus.Saving)
        when (val result = memos.saveDraft(draft)) {
            is DataResult.Success -> {
                stored = result.value
                onStatus(SaveStatus.Saved)
                null
            }
            is DataResult.Failure -> {
                onStatus(SaveStatus.Failed)
                result.error
            }
        }
    }

    suspend fun discard() = lock.withLock {
        closed = true
        if (stored != null) memos.discardDraft(id)
        stored = null
    }

    /** Stops further saves; the draft already stored stays. */
    suspend fun close() = lock.withLock { closed = true }

    suspend fun send(draft: MemoDraft): DataResult<Memo> = lock.withLock {
        memos.send(draft).also {
            if (it is DataResult.Success) {
                closed = true
                stored = null
            }
        }
    }

    private fun MemoDraft.sameContentAs(other: MemoDraft?) = other != null && copy(updatedAt = null) == other.copy(updatedAt = null)
}
