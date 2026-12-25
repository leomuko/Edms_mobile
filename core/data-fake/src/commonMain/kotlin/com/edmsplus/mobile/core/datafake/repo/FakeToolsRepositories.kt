package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.person
import com.edmsplus.mobile.core.datafake.store.restoreFromBin
import com.edmsplus.mobile.core.domain.DelegationId
import com.edmsplus.mobile.core.domain.DeletedItemId
import com.edmsplus.mobile.core.domain.TeamId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.tools.Delegate
import com.edmsplus.mobile.core.domain.tools.DelegateChoice
import com.edmsplus.mobile.core.domain.tools.Delegation
import com.edmsplus.mobile.core.domain.tools.DelegationDraft
import com.edmsplus.mobile.core.domain.tools.DelegationRepository
import com.edmsplus.mobile.core.domain.tools.DelegationStatus
import com.edmsplus.mobile.core.domain.tools.Delegations
import com.edmsplus.mobile.core.domain.tools.DeletedItem
import com.edmsplus.mobile.core.domain.tools.RecycleBinRepository
import com.edmsplus.mobile.core.domain.tools.Team
import com.edmsplus.mobile.core.domain.tools.TeamMember
import com.edmsplus.mobile.core.domain.tools.TeamRepository
import com.edmsplus.mobile.core.domain.tools.TeamRole
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

internal class FakeTeamRepository(private val store: FakeStore) : TeamRepository {
    override fun teams(): Flow<LoadState<List<Team>>> = store.observe(empty = emptyList()) { it.ws.teams.sortedBy { t -> t.name.lowercase() } }

    override fun team(id: TeamId): Flow<LoadState<Team>> = store.observeEntity { w -> w.ws.teams.firstOrNull { it.id == id } }

    override suspend fun create(name: String, description: String, members: List<UserNo>): DataResult<Team> = store.act {
        if (name.isBlank()) return@act DataResult.Failure(DataError.Validation(mapOf("name" to "Name the team")))
        val w = store.world.value
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val people = members.distinct().filter { it != me.userNo }.mapNotNull { w.ws.person(it) }
        val team = Team(TeamId(store.newId("team")), name.trim(), description.trim(), listOf(TeamMember(me, TeamRole.OWNER)) + people.map { TeamMember(it, TeamRole.MEMBER) }, emptyList(), null)
        store.updateWs { it.copy(teams = it.teams + team) }
        DataResult.Success(team)
    }
}

internal class FakeDelegationRepository(private val store: FakeStore) : DelegationRepository {
    private fun Delegation.at(now: Instant) = copy(
        status = when {
            validUntil <= now -> DelegationStatus.PAST
            validFrom > now -> DelegationStatus.UPCOMING
            else -> DelegationStatus.ACTIVE
        },
    )

    override fun delegations(): Flow<LoadState<Delegations>> = store.observe(empty = Delegations(emptyList(), emptyList(), emptyList())) { w ->
        val all = w.ws.delegations.map { it.at(store.now()) }
        Delegations(
            active = all.filter { it.status == DelegationStatus.ACTIVE }.sortedByDescending { it.validFrom },
            upcoming = all.filter { it.status == DelegationStatus.UPCOMING }.sortedBy { it.validFrom },
            past = all.filter { it.status == DelegationStatus.PAST }.sortedByDescending { it.validFrom },
        )
    }

    override suspend fun create(draft: DelegationDraft): DataResult<Delegation> = store.act {
        val w = store.world.value
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val now = store.now()
        val delegate: Delegate? = when (val c = draft.delegate) {
            is DelegateChoice.User -> w.ws.person(c.userNo)?.takeIf { it.userNo != me.userNo }?.let { Delegate.User(it) }
            is DelegateChoice.ByRole -> w.ws.roles.firstOrNull { it.roleNo == c.roleNo }?.let { Delegate.ByRole(it) }
            null -> null
        }
        val from = draft.validFrom
        val until = draft.validUntil
        val errors = buildMap {
            if (delegate == null) put("delegate", "Choose a colleague or a role other than yourself")
            if (draft.coverage.isEmpty()) put("coverage", "Choose what to cover")
            if (from == null) put("validFrom", "Choose a start")
            if (until == null) put("validUntil", "Choose an end")
            if (from != null && until != null && until <= from) put("validUntil", "The end must be after the start")
            if (until != null && until <= now) put("validUntil", "The end must be in the future")
        }
        if (errors.isNotEmpty() || delegate == null || from == null || until == null) return@act DataResult.Failure(DataError.Validation(errors))
        val delegation = Delegation(DelegationId(store.newId("dlg")), me, delegate, draft.coverage, from, until, draft.note.trim().ifEmpty { null }, DelegationStatus.UPCOMING).at(now)
        store.updateWs { it.copy(delegations = it.delegations + delegation) }
        DataResult.Success(delegation)
    }

    override suspend fun endNow(id: DelegationId): DataResult<Unit> = store.act {
        val now = store.now()
        val existing = store.world.value.ws.delegations.firstOrNull { it.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        if (existing.at(now).status != DelegationStatus.ACTIVE) return@act DataResult.Failure(DataError.Conflict)
        store.updateWs { it.copy(delegations = it.delegations.map { d -> if (d.id == id) d.copy(validUntil = now) else d }) }
        DataResult.Success(Unit)
    }
}

internal class FakeRecycleBinRepository(private val store: FakeStore) : RecycleBinRepository {
    override fun items(query: String): Flow<LoadState<List<DeletedItem>>> = store.observe(empty = emptyList()) { w ->
        val q = query.trim()
        w.ws.deleted.map { it.meta }.filter { q.isEmpty() || it.name.contains(q, true) || it.originalPath.contains(q, true) }.sortedByDescending { it.deletedAt }
    }

    override suspend fun restore(id: DeletedItemId): DataResult<Unit> = store.act {
        val me = store.world.value.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val entry = store.world.value.ws.deleted.firstOrNull { it.meta.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        store.updateWs { it.restoreFromBin(entry, me, store.now()) }
        DataResult.Success(Unit)
    }

    override suspend fun deletePermanently(id: DeletedItemId): DataResult<Unit> = store.act {
        val entry = store.world.value.ws.deleted.firstOrNull { it.meta.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        if (entry.meta.protection != null) return@act DataResult.Failure(DataError.Forbidden)
        store.updateWs { it.copy(deleted = it.deleted.filter { d -> d.meta.id != id }) }
        DataResult.Success(Unit)
    }
}
