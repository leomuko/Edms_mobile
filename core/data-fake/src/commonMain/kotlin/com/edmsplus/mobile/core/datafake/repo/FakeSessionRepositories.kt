package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.seed.Seed
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.MappedStateFlow
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.InvitationId
import com.edmsplus.mobile.core.domain.JoinRequestId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.people.Department
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.people.Role
import com.edmsplus.mobile.core.domain.session.EmailRules
import com.edmsplus.mobile.core.domain.session.Invitation
import com.edmsplus.mobile.core.domain.session.JoinRequest
import com.edmsplus.mobile.core.domain.session.JoinRequestStatus
import com.edmsplus.mobile.core.domain.session.PasswordRules
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.session.WorkspaceRepository
import com.edmsplus.mobile.core.domain.session.WorkspaceRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

private fun validation(field: String, message: String) = DataResult.Failure(DataError.Validation(mapOf(field to message)))

internal class FakeSessionRepository(private val store: FakeStore) : SessionRepository {
    override val session: StateFlow<Session> = MappedStateFlow(store.world) { it.session }

    override suspend fun signIn(email: String, password: String, keepSignedIn: Boolean): DataResult<Unit> = store.act {
        val problems = buildMap {
            if (!EmailRules.isValid(email)) put("email", "Enter a valid e-mail address")
            if (password.isEmpty()) put("password", "Enter your password")
        }
        when {
            problems.isNotEmpty() -> DataResult.Failure(DataError.Validation(problems))
            password == "wrong" -> DataResult.Failure(DataError.Unauthorized)
            else -> {
                store.keepSignedIn.value = keepSignedIn
                signedIn()
                DataResult.Success(Unit)
            }
        }
    }

    override suspend fun signInWithGoogle(keepSignedIn: Boolean): DataResult<Unit> = store.act {
        store.keepSignedIn.value = keepSignedIn
        signedIn()
        DataResult.Success(Unit)
    }

    override suspend fun signInWithMicrosoft(keepSignedIn: Boolean): DataResult<Unit> = signInWithGoogle(keepSignedIn)

    private fun signedIn() = store.update { w ->
        w.copy(session = Session.NeedsWorkspace(Seed.me(w, Seed.NORTHWIND)))
    }

    override suspend fun register(fullName: String, email: String, password: String): DataResult<Unit> = store.act {
        val problems = buildMap {
            if (fullName.isBlank()) put("name", "Enter your full name")
            if (!EmailRules.isValid(email)) put("email", "Enter a valid e-mail address")
            if (!PasswordRules.evaluate(password).satisfied) put("password", "Use 8 or more characters with a letter and a number")
        }
        if (problems.isEmpty()) DataResult.Success(Unit) else DataResult.Failure(DataError.Validation(problems))
    }

    override suspend fun resendVerification(email: String): DataResult<Unit> = store.act { DataResult.Success(Unit) }

    override suspend fun requestPasswordReset(email: String): DataResult<Unit> = store.act {
        if (EmailRules.isValid(email)) DataResult.Success(Unit) else validation("email", "Enter a valid e-mail address")
    }

    override suspend fun selectWorkspace(id: WorkspaceId): DataResult<Unit> = enter(id)

    override suspend fun switchWorkspace(id: WorkspaceId): DataResult<Unit> = enter(id)

    private suspend fun enter(id: WorkspaceId): DataResult<Unit> = store.act {
        val w = store.world.value
        if (w.session is Session.SignedOut) return@act DataResult.Failure(DataError.Unauthorized)
        val workspace = w.workspaces.firstOrNull { it.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        store.update { it.copy(session = Session.Active(Seed.me(it, id), workspace)) }
        DataResult.Success(Unit)
    }

    override suspend fun signOut() {
        store.update { it.copy(session = Session.SignedOut) }
    }
}

internal class FakeWorkspaceRepository(private val store: FakeStore) : WorkspaceRepository {
    override fun workspaces(): Flow<LoadState<List<Workspace>>> = store.observe(empty = emptyList()) { it.workspaces }

    override fun invitations(): Flow<LoadState<List<Invitation>>> = store.observe(empty = emptyList()) { it.invitations.sortedByDescending { i -> i.invitedAt } }

    override fun joinRequests(): Flow<LoadState<List<JoinRequest>>> = store.observe(empty = emptyList()) { it.joinRequests.sortedByDescending { r -> r.requestedAt } }

    override suspend fun acceptInvitation(id: InvitationId): DataResult<Workspace> = store.act {
        val w = store.world.value
        val invitation = w.invitations.firstOrNull { it.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val workspace = Workspace(invitation.workspaceId, invitation.workspaceName, invitation.role, memberCount = 8)
        store.update {
            it.copy(
                invitations = it.invitations - invitation,
                workspaces = if (it.workspaces.any { x -> x.id == workspace.id }) it.workspaces else it.workspaces + workspace,
                data = if (workspace.id in it.data) it.data else it.data + (workspace.id to Seed.emptyWorkspace(store.now(), me)),
            )
        }
        DataResult.Success(workspace)
    }

    override suspend fun declineInvitation(id: InvitationId): DataResult<Unit> = store.act {
        if (store.world.value.invitations.none { it.id == id }) return@act DataResult.Failure(DataError.NotFound)
        store.update { it.copy(invitations = it.invitations.filter { i -> i.id != id }) }
        DataResult.Success(Unit)
    }

    override suspend fun requestToJoin(id: WorkspaceId, message: String): DataResult<JoinRequest> = store.act {
        val w = store.world.value
        val name = w.knownOrganizations[id] ?: w.workspaces.firstOrNull { it.id == id }?.name ?: return@act DataResult.Failure(DataError.NotFound)
        val isMember = w.workspaces.any { it.id == id }
        val hasPendingRequest = w.joinRequests.any { it.workspaceId == id && it.status == JoinRequestStatus.PENDING }
        if (isMember || hasPendingRequest) return@act DataResult.Failure(DataError.Conflict)
        val request = JoinRequest(JoinRequestId(store.newId("jr")), id, name, message.trim(), JoinRequestStatus.PENDING, store.now())
        store.update { it.copy(joinRequests = it.joinRequests + request) }
        DataResult.Success(request)
    }

    override suspend fun cancelRequest(id: JoinRequestId): DataResult<Unit> = store.act {
        val request = store.world.value.joinRequests.firstOrNull { it.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        if (request.status != JoinRequestStatus.PENDING) return@act DataResult.Failure(DataError.Conflict)
        store.update { w -> w.copy(joinRequests = w.joinRequests.map { if (it.id == id) it.copy(status = JoinRequestStatus.CANCELLED) else it }) }
        DataResult.Success(Unit)
    }

    override suspend fun createOrganization(name: String): DataResult<Workspace> = store.act {
        val trimmed = name.trim()
        if (trimmed.length !in 2..80) return@act validation("name", "Use 2 to 80 characters")
        val w = store.world.value
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val workspace = Workspace(WorkspaceId(800L + w.workspaces.size), trimmed, WorkspaceRole.ADMIN, 1)
        store.update { it.copy(workspaces = it.workspaces + workspace, data = it.data + (workspace.id to Seed.emptyWorkspace(store.now(), me))) }
        DataResult.Success(workspace)
    }
}

internal class FakeDirectoryRepository(private val store: FakeStore) : DirectoryRepository {
    override fun people(query: String, departmentId: DepartmentId?): Flow<LoadState<List<Person>>> = store.observe(empty = emptyList()) { w ->
        val q = query.trim()
        w.ws.people
            .filter { departmentId == null || it.departmentId == departmentId }
            .filter { q.isEmpty() || it.name.contains(q, true) || it.email.contains(q, true) || it.jobTitle.contains(q, true) }
            .sortedBy { it.name }
    }

    override fun departments(): Flow<LoadState<List<Department>>> = store.observe(empty = emptyList()) { it.ws.departments }

    override fun roles(): Flow<LoadState<List<Role>>> = store.observe(empty = emptyList()) { it.ws.roles }

    override suspend fun person(userNo: UserNo): DataResult<Person> = store.act {
        store.world.value.ws.people.firstOrNull { it.userNo == userNo }?.let { DataResult.Success(it) } ?: DataResult.Failure(DataError.NotFound)
    }
}
