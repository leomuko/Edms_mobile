package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.domain.CircularId
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.LetterId
import com.edmsplus.mobile.core.domain.communications.Circular
import com.edmsplus.mobile.core.domain.communications.CircularCounts
import com.edmsplus.mobile.core.domain.communications.CircularFilter
import com.edmsplus.mobile.core.domain.communications.CircularRepository
import com.edmsplus.mobile.core.domain.communications.Letter
import com.edmsplus.mobile.core.domain.communications.LetterCounts
import com.edmsplus.mobile.core.domain.communications.LetterDirection
import com.edmsplus.mobile.core.domain.communications.LetterFilter
import com.edmsplus.mobile.core.domain.communications.LetterRepository
import com.edmsplus.mobile.core.domain.plainText
import kotlinx.coroutines.flow.Flow

internal class FakeLetterRepository(private val store: FakeStore) : LetterRepository {
    override fun letters(filter: LetterFilter, query: String): Flow<LoadState<List<Letter>>> = store.observe(empty = emptyList()) { w ->
        val q = query.trim()
        w.ws.letters.filter {
            when (filter) {
                LetterFilter.IN_TRAY -> it.direction == LetterDirection.IN_TRAY
                LetterFilter.UNREAD -> it.isUnread
                LetterFilter.OUT_TRAY -> it.direction == LetterDirection.OUT_TRAY
            }
        }.filter { q.isEmpty() || it.subject.contains(q, true) || it.reference.contains(q, true) || it.from.organization.contains(q, true) || it.to.organization.contains(q, true) || it.body.plainText().contains(q, true) }
            .sortedByDescending { it.sentAt }
    }

    override fun counts(): Flow<LoadState<LetterCounts>> = store.observe(empty = LetterCounts(0, 0)) { w -> LetterCounts(w.ws.letters.count { it.isUnread }, w.ws.letters.count { it.needsAction }) }

    override fun letter(id: LetterId): Flow<LoadState<Letter>> = store.observeEntity { w -> w.ws.letters.firstOrNull { it.id == id } }

    private fun edit(id: LetterId, change: (Letter) -> DataResult<Letter>): DataResult<Unit> {
        val letter = store.world.value.ws.letters.firstOrNull { it.id == id } ?: return DataResult.Failure(DataError.NotFound)
        return when (val result = change(letter)) {
            is DataResult.Failure -> result
            is DataResult.Success -> {
                store.updateWs { it.copy(letters = it.letters.map { l -> if (l.id == id) result.value else l }).withRead(ItemTarget.Letter(id)) }
                DataResult.Success(Unit)
            }
        }
    }

    override suspend fun markRead(id: LetterId): DataResult<Unit> = store.act {
        edit(id) { l -> DataResult.Success(if (l.direction == LetterDirection.OUT_TRAY || l.readAt != null) l else l.copy(readAt = store.now())) }
    }

    override suspend fun markUnread(id: LetterId): DataResult<Unit> = store.act {
        val letter = store.world.value.ws.letters.firstOrNull { it.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        store.updateWs { it.copy(letters = it.letters.map { l -> if (l.id == id && letter.direction == LetterDirection.IN_TRAY) l.copy(readAt = null) else l }) }
        DataResult.Success(Unit)
    }

    override suspend fun acknowledge(id: LetterId): DataResult<Unit> = store.act {
        edit(id) { l ->
            if (!l.requiresAcknowledgement || l.direction == LetterDirection.OUT_TRAY) {
                DataResult.Failure(DataError.Validation(mapOf("id" to "This letter does not ask for acknowledgement")))
            } else {
                DataResult.Success(l.copy(acknowledgedAt = l.acknowledgedAt ?: store.now(), readAt = l.readAt ?: store.now()))
            }
        }
    }
}

internal class FakeCircularRepository(private val store: FakeStore) : CircularRepository {
    override fun circulars(filter: CircularFilter, query: String): Flow<LoadState<List<Circular>>> = store.observe(empty = emptyList()) { w ->
        val q = query.trim()
        w.ws.circulars.filter {
            when (filter) {
                CircularFilter.ALL -> true
                CircularFilter.UNREAD -> it.isUnread
                CircularFilter.NEEDS_ACTION -> it.needsAction
            }
        }.filter { q.isEmpty() || it.subject.contains(q, true) || it.sender.name.contains(q, true) || it.body.plainText().contains(q, true) }
            .sortedByDescending { it.sentAt }
    }

    override fun counts(): Flow<LoadState<CircularCounts>> = store.observe(empty = CircularCounts(0, 0)) { w -> CircularCounts(w.ws.circulars.count { it.isUnread }, w.ws.circulars.count { it.needsAction }) }

    override fun circular(id: CircularId): Flow<LoadState<Circular>> = store.observeEntity { w -> w.ws.circulars.firstOrNull { it.id == id } }

    private fun edit(id: CircularId, change: (Circular) -> DataResult<Circular>): DataResult<Unit> {
        val circular = store.world.value.ws.circulars.firstOrNull { it.id == id } ?: return DataResult.Failure(DataError.NotFound)
        return when (val result = change(circular)) {
            is DataResult.Failure -> result
            is DataResult.Success -> {
                store.updateWs { it.copy(circulars = it.circulars.map { c -> if (c.id == id) result.value else c }).withRead(ItemTarget.Circular(id)) }
                DataResult.Success(Unit)
            }
        }
    }

    override suspend fun markRead(id: CircularId): DataResult<Unit> = store.act {
        edit(id) { c -> DataResult.Success(if (c.readAt != null) c else c.copy(readAt = store.now())) }
    }

    override suspend fun acknowledge(id: CircularId): DataResult<Unit> = store.act {
        edit(id) { c ->
            if (!c.requiresAcknowledgement) {
                DataResult.Failure(DataError.Validation(mapOf("id" to "This circular does not ask for acknowledgement")))
            } else {
                DataResult.Success(c.copy(acknowledgedAt = c.acknowledgedAt ?: store.now(), readAt = c.readAt ?: store.now()))
            }
        }
    }
}
