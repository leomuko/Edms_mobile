package com.edmsplus.mobile.core.domain.session

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.InvitationId
import com.edmsplus.mobile.core.domain.JoinRequestId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.people.Person
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

enum class WorkspaceRole { ADMIN, NORMAL }

data class Workspace(val id: WorkspaceId, val name: String, val role: WorkspaceRole, val memberCount: Int)

sealed interface Session {
    data object SignedOut : Session

    /** Signed in, no workspace chosen yet (Select workspace screen). */
    data class NeedsWorkspace(val user: Person) : Session

    data class Active(val user: Person, val workspace: Workspace) : Session
}

/**
 * Whose work is on screen. Anything kept in memory beyond one screen belongs to one owner: see [SessionBound].
 */
data class SessionOwner(val user: UserNo, val workspace: WorkspaceId)

/** Null while nobody is signed in or no workspace is chosen. */
val Session.owner: SessionOwner? get() = (this as? Session.Active)?.let { SessionOwner(it.user.userNo, it.workspace.id) }

data class Invitation(
    val id: InvitationId,
    val workspaceId: WorkspaceId,
    val workspaceName: String,
    val invitedBy: String,
    val role: WorkspaceRole,
    val invitedAt: Instant,
)

enum class JoinRequestStatus { PENDING, APPROVED, REJECTED, CANCELLED }

data class JoinRequest(
    val id: JoinRequestId,
    val workspaceId: WorkspaceId,
    val workspaceName: String,
    val message: String,
    val status: JoinRequestStatus,
    val requestedAt: Instant,
)

/**
 * Sign-in rules of the demo (A1 to A3), all returned as [DataResult.Failure]:
 * - malformed e-mail or empty password: `Validation` with field `email` / `password`
 * - password exactly `wrong`: `Unauthorized`
 * - register: `Validation` for `name`, `email`, `password` (see [PasswordRules])
 * - password reset never reveals whether the account exists: valid e-mail always succeeds
 */
interface SessionRepository {
    /** Current session. Starts as [Session.SignedOut]. The shell chooses the graph from this. */
    val session: StateFlow<Session>

    /** On success the session becomes [Session.NeedsWorkspace]. */
    suspend fun signIn(email: String, password: String, keepSignedIn: Boolean): DataResult<Unit>

    suspend fun signInWithGoogle(keepSignedIn: Boolean): DataResult<Unit>

    suspend fun signInWithMicrosoft(keepSignedIn: Boolean): DataResult<Unit>

    /** Creates the account; the user must verify by e-mail, so the session does not change. */
    suspend fun register(fullName: String, email: String, password: String): DataResult<Unit>

    suspend fun resendVerification(email: String): DataResult<Unit>

    suspend fun requestPasswordReset(email: String): DataResult<Unit>

    /** From [Session.NeedsWorkspace] to [Session.Active]. */
    suspend fun selectWorkspace(id: WorkspaceId): DataResult<Unit>

    /** From [Session.Active] to another workspace. All data flows switch to it. */
    suspend fun switchWorkspace(id: WorkspaceId): DataResult<Unit>

    suspend fun signOut()
}

interface WorkspaceRepository {
    fun workspaces(): Flow<LoadState<List<Workspace>>>

    fun invitations(): Flow<LoadState<List<Invitation>>>

    fun joinRequests(): Flow<LoadState<List<JoinRequest>>>

    /** Adds the organization to [workspaces] and removes the invitation. */
    suspend fun acceptInvitation(id: InvitationId): DataResult<Workspace>

    suspend fun declineInvitation(id: InvitationId): DataResult<Unit>

    /**
     * `NotFound` when no organization has that id; `Conflict` when the user is already a member or already has a
     * pending request. Known test ids are in docs/domain-api.md.
     */
    suspend fun requestToJoin(id: WorkspaceId, message: String): DataResult<JoinRequest>

    suspend fun cancelRequest(id: JoinRequestId): DataResult<Unit>

    /** Name must be 2 to 80 characters. The new organization is added with role ADMIN. */
    suspend fun createOrganization(name: String): DataResult<Workspace>
}

object EmailRules {
    fun isValid(email: String): Boolean {
        val e = email.trim()
        val at = e.indexOf('@')
        if (at < 1 || at != e.lastIndexOf('@') || e.any { it.isWhitespace() }) return false
        val domain = e.substring(at + 1)
        return domain.contains('.') && !domain.startsWith('.') && !domain.endsWith('.')
    }
}

/** Live password checklist for registration: 8+ characters, a number and a letter. */
data class PasswordRules(val longEnough: Boolean, val hasNumber: Boolean, val hasLetter: Boolean) {
    val satisfied: Boolean get() = longEnough && hasNumber && hasLetter

    companion object {
        const val MIN_LENGTH = 8

        fun evaluate(password: String) = PasswordRules(
            longEnough = password.length >= MIN_LENGTH,
            hasNumber = password.any { it.isDigit() },
            hasLetter = password.any { it.isLetter() },
        )
    }
}
