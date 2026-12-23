package com.edmsplus.mobile.feature.auth

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.InvitationId
import com.edmsplus.mobile.core.domain.JoinRequestId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.session.Invitation
import com.edmsplus.mobile.core.domain.session.JoinRequest
import com.edmsplus.mobile.core.domain.session.JoinRequestStatus
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.session.WorkspaceRepository
import com.edmsplus.mobile.core.domain.session.WorkspaceRole
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Every call is recorded; [gate] holds the next password sign-in open so a test can tap twice. */
internal class FakeSessionRepository : SessionRepository {
    override val session = MutableStateFlow<Session>(Session.SignedOut)

    var signInResult: DataResult<Unit> = DataResult.Success(Unit)
    var registerResult: DataResult<Unit> = DataResult.Success(Unit)
    var resendResult: DataResult<Unit> = DataResult.Success(Unit)
    var resetResult: DataResult<Unit> = DataResult.Success(Unit)
    var selectResult: DataResult<Unit> = DataResult.Success(Unit)
    var gate: CompletableDeferred<Unit>? = null

    val signIns = mutableListOf<Triple<String, String, Boolean>>()
    val registrations = mutableListOf<Triple<String, String, String>>()
    var resendCalls = 0
    var resetCalls = 0
    var googleCalls = 0
    var signOutCalls = 0
    var googleKeepSignedIn: Boolean? = null
    val selected = mutableListOf<WorkspaceId>()
    val switched = mutableListOf<WorkspaceId>()

    override suspend fun signIn(email: String, password: String, keepSignedIn: Boolean): DataResult<Unit> {
        signIns += Triple(email, password, keepSignedIn)
        gate?.await()
        return signInResult
    }

    override suspend fun signInWithGoogle(keepSignedIn: Boolean): DataResult<Unit> {
        googleCalls++
        googleKeepSignedIn = keepSignedIn
        gate?.await()
        return signInResult
    }

    override suspend fun signInWithMicrosoft(keepSignedIn: Boolean): DataResult<Unit> = signInResult

    override suspend fun register(fullName: String, email: String, password: String): DataResult<Unit> {
        registrations += Triple(fullName, email, password)
        return registerResult
    }

    override suspend fun resendVerification(email: String): DataResult<Unit> {
        resendCalls++
        return resendResult
    }

    override suspend fun requestPasswordReset(email: String): DataResult<Unit> {
        resetCalls++
        return resetResult
    }

    override suspend fun selectWorkspace(id: WorkspaceId): DataResult<Unit> {
        selected += id
        return selectResult
    }

    override suspend fun switchWorkspace(id: WorkspaceId): DataResult<Unit> {
        switched += id
        return selectResult
    }

    override suspend fun signOut() {
        signOutCalls++
    }
}

internal class FakeWorkspaceRepository : WorkspaceRepository {
    val workspaceList = MutableStateFlow<LoadState<List<Workspace>>>(LoadState.Content(emptyList()))
    val invitationList = MutableStateFlow<LoadState<List<Invitation>>>(LoadState.Content(emptyList()))
    val requestList = MutableStateFlow<LoadState<List<JoinRequest>>>(LoadState.Content(emptyList()))

    var requestResult: (WorkspaceId) -> DataResult<JoinRequest> = { id -> DataResult.Success(joinRequest(id)) }
    var createResult: (String) -> DataResult<Workspace> = { name -> DataResult.Success(workspace(1, name)) }
    var declineResult: DataResult<Unit> = DataResult.Success(Unit)

    val joinedRequests = mutableListOf<Pair<WorkspaceId, String>>()
    val declined = mutableListOf<InvitationId>()
    val cancelled = mutableListOf<JoinRequestId>()
    val accepted = mutableListOf<InvitationId>()

    override fun workspaces(): Flow<LoadState<List<Workspace>>> = workspaceList
    override fun invitations(): Flow<LoadState<List<Invitation>>> = invitationList
    override fun joinRequests(): Flow<LoadState<List<JoinRequest>>> = requestList

    override suspend fun acceptInvitation(id: InvitationId): DataResult<Workspace> {
        accepted += id
        return DataResult.Success(workspace(330, "Harbor Trust"))
    }

    override suspend fun declineInvitation(id: InvitationId): DataResult<Unit> {
        declined += id
        return declineResult
    }

    override suspend fun requestToJoin(id: WorkspaceId, message: String): DataResult<JoinRequest> {
        joinedRequests += id to message
        return requestResult(id)
    }

    override suspend fun cancelRequest(id: JoinRequestId): DataResult<Unit> {
        cancelled += id
        return DataResult.Success(Unit)
    }

    override suspend fun createOrganization(name: String): DataResult<Workspace> = createResult(name)
}

internal fun workspace(id: Long, name: String, role: WorkspaceRole = WorkspaceRole.NORMAL) =
    Workspace(WorkspaceId(id), name, role, memberCount = 12)

internal fun joinRequest(id: WorkspaceId, status: JoinRequestStatus = JoinRequestStatus.PENDING) = JoinRequest(
    id = JoinRequestId("jr-${id.value}"),
    workspaceId = id,
    workspaceName = "Org ${id.value}",
    message = "",
    status = status,
    requestedAt = Instant.fromEpochSeconds(0),
)

internal fun invitation(id: String, name: String) = Invitation(
    id = InvitationId(id),
    workspaceId = WorkspaceId(330),
    workspaceName = name,
    invitedBy = "Daniel Mensah",
    role = WorkspaceRole.NORMAL,
    invitedAt = Instant.fromEpochSeconds(0),
)

internal fun fakeUser() = Person(
    userNo = UserNo(1),
    name = "Amara Okello",
    email = "amara.okello@example.com",
    jobTitle = "Operations Manager",
    department = "Operations",
    departmentId = DepartmentId(1),
    avatarSeed = 3,
)
