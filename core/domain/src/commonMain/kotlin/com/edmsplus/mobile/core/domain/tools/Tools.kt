package com.edmsplus.mobile.core.domain.tools

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.AssistantMessageId
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.DelegationId
import com.edmsplus.mobile.core.domain.DeletedItemId
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.RoleNo
import com.edmsplus.mobile.core.domain.TeamId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.people.Role
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

enum class TeamRole { OWNER, MEMBER }

data class TeamMember(val person: Person, val role: TeamRole)

data class Team(
    val id: TeamId,
    val name: String,
    val description: String,
    val members: List<TeamMember>,
    val sharedFiles: List<FileItem>,
    /** The team's chat, for "Open chat". */
    val conversationId: ConversationId?,
)

interface TeamRepository {
    fun teams(): Flow<LoadState<List<Team>>>

    fun team(id: TeamId): Flow<LoadState<Team>>

    /** `Validation`: `name` required. The user becomes owner. */
    suspend fun create(name: String, description: String, members: List<UserNo>): DataResult<Team>
}

enum class WorkType { WORKFLOW, MEMO, TASK }

enum class DelegationStatus { ACTIVE, UPCOMING, PAST }

/** Who covers: a colleague or everyone holding a role. */
sealed interface Delegate {
    data class User(val person: Person) : Delegate
    data class ByRole(val role: Role) : Delegate
}

data class Delegation(
    val id: DelegationId,
    val from: Person,
    val delegate: Delegate,
    val coverage: Set<WorkType>,
    val validFrom: Instant,
    val validUntil: Instant,
    val note: String?,
    val status: DelegationStatus,
)

/** Both lists newest first by start. [active] is non-empty while the user is out of office. */
data class Delegations(val active: List<Delegation>, val upcoming: List<Delegation>, val past: List<Delegation>)

sealed interface DelegateChoice {
    data class User(val userNo: UserNo) : DelegateChoice
    data class ByRole(val roleNo: RoleNo) : DelegateChoice
}

data class DelegationDraft(
    val delegate: DelegateChoice?,
    val coverage: Set<WorkType> = WorkType.entries.toSet(),
    val validFrom: Instant?,
    val validUntil: Instant?,
    val note: String = "",
)

interface DelegationRepository {
    fun delegations(): Flow<LoadState<Delegations>>

    /**
     * `Validation`: `delegate` required and not the user, `coverage` not empty, `validUntil` after `validFrom`
     * (and in the future).
     */
    suspend fun create(draft: DelegationDraft): DataResult<Delegation>

    /** Ends an active delegation now. */
    suspend fun endNow(id: DelegationId): DataResult<Unit>
}

/** Why an item cannot be deleted for good. */
sealed interface Protection {
    data class LegalHold(val caseReference: String) : Protection
    data class Retention(val until: Instant) : Protection
}

data class DeletedItem(
    val id: DeletedItemId,
    val name: String,
    val isFolder: Boolean,
    val kind: FileKind?,
    val sizeBytes: Long?,
    /** Children for folders. */
    val itemCount: Int?,
    /** For example "Finance / Budgets". */
    val originalPath: String,
    val deletedBy: Person,
    val deletedAt: Instant,
    /** The bin empties the item on this date. */
    val purgeAt: Instant,
    val protection: Protection?,
)

interface RecycleBinRepository {
    /** Most recently deleted first. [query] matches the name and path. */
    fun items(query: String = ""): Flow<LoadState<List<DeletedItem>>>

    /** Back to the original folder, or to the top level when that folder is gone. */
    suspend fun restore(id: DeletedItemId): DataResult<Unit>

    /** `Forbidden` when [DeletedItem.protection] is set. The UI should explain instead of offering it. */
    suspend fun deletePermanently(id: DeletedItemId): DataResult<Unit>
}

enum class AssistantRole { USER, ASSISTANT }

data class AssistantLink(val label: String, val target: ItemTarget)

data class AssistantMessage(
    val id: AssistantMessageId,
    val role: AssistantRole,
    val text: String,
    val links: List<AssistantLink>,
    /** True while the answer is still arriving; [text] grows. */
    val streaming: Boolean,
    val at: Instant,
)

interface AssistantRepository {
    val suggestions: List<String>

    /** The conversation so far, oldest first. Streaming answers update the last message in place. */
    fun messages(): Flow<List<AssistantMessage>>

    /**
     * Adds the question and streams a canned answer into [messages], returning when it is complete.
     * Cancelling stops the stream and leaves the partial answer, no longer streaming.
     */
    suspend fun ask(question: String): DataResult<Unit>

    suspend fun clear()
}
