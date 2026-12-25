package com.edmsplus.mobile.core.datafake.store

import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.SignInRequestId
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.communications.Circular
import com.edmsplus.mobile.core.domain.communications.Letter
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.communications.MemoDraft
import com.edmsplus.mobile.core.domain.documents.FileActivity
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.FileVersion
import com.edmsplus.mobile.core.domain.documents.Folder
import com.edmsplus.mobile.core.domain.messages.Conversation
import com.edmsplus.mobile.core.domain.messages.Message
import com.edmsplus.mobile.core.domain.notifications.Notification
import com.edmsplus.mobile.core.domain.people.Department
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.people.Role
import com.edmsplus.mobile.core.domain.planner.CalendarEvent
import com.edmsplus.mobile.core.domain.planner.Meeting
import com.edmsplus.mobile.core.domain.profile.AppPreferences
import com.edmsplus.mobile.core.domain.profile.NotificationPreferences
import com.edmsplus.mobile.core.domain.profile.Profile
import com.edmsplus.mobile.core.domain.profile.SavedSignature
import com.edmsplus.mobile.core.domain.session.Invitation
import com.edmsplus.mobile.core.domain.session.JoinRequest
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.domain.tools.AssistantMessage
import com.edmsplus.mobile.core.domain.tools.Delegation
import com.edmsplus.mobile.core.domain.tools.DeletedItem
import com.edmsplus.mobile.core.domain.tools.Team
import com.edmsplus.mobile.core.domain.websignin.BackupCode
import com.edmsplus.mobile.core.domain.websignin.SignInHistoryEntry
import com.edmsplus.mobile.core.domain.websignin.WebSignInDevice
import com.edmsplus.mobile.core.domain.websignin.WebSignInRequest

/** A recycle bin entry plus what is needed to bring it back. */
internal data class DeletedEntry(
    val meta: DeletedItem,
    val folders: List<Folder>,
    val files: List<FileItem>,
    val originalParent: com.edmsplus.mobile.core.domain.FolderId?,
)

/** Everything that belongs to one workspace. Derived values (counts, statuses) are computed when read. */
internal data class WorkspaceData(
    val people: List<Person> = emptyList(),
    val departments: List<Department> = emptyList(),
    val roles: List<Role> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val files: List<FileItem> = emptyList(),
    val uploadedContent: Map<FileId, FileContent.Bytes> = emptyMap(),
    val versions: Map<FileId, List<FileVersion>> = emptyMap(),
    val activity: Map<FileId, List<FileActivity>> = emptyMap(),
    val recentSearches: List<String> = emptyList(),
    val workflows: List<com.edmsplus.mobile.core.domain.workflows.Workflow> = emptyList(),
    /** Workflows that change under the user once, so acting on them returns Conflict. */
    val pendingConflicts: Set<WorkflowId> = emptySet(),
    val memos: List<Memo> = emptyList(),
    val drafts: List<MemoDraft> = emptyList(),
    val letters: List<Letter> = emptyList(),
    val circulars: List<Circular> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val notifications: List<Notification> = emptyList(),
    val conversations: List<Conversation> = emptyList(),
    val messages: List<Message> = emptyList(),
    val events: List<CalendarEvent> = emptyList(),
    val meetings: List<Meeting> = emptyList(),
    val teams: List<Team> = emptyList(),
    val delegations: List<Delegation> = emptyList(),
    val deleted: List<DeletedEntry> = emptyList(),
    val assistant: List<AssistantMessage> = emptyList(),
)

internal data class WebSignInData(
    val enabled: Boolean,
    val enrolledAt: kotlin.time.Instant?,
    val devices: List<WebSignInDevice>,
    val requests: List<WebSignInRequest>,
    /** The number the computer shows, per request. */
    val numbers: Map<SignInRequestId, String>,
    val history: List<SignInHistoryEntry>,
    val backupCodes: List<BackupCode>,
)

/** The whole in-memory world. One value, replaced atomically, so every repository sees the same state. */
internal data class World(
    val session: Session,
    val workspaces: List<Workspace>,
    val invitations: List<Invitation>,
    val joinRequests: List<JoinRequest>,
    /** Organizations the user can ask to join, by id. */
    val knownOrganizations: Map<WorkspaceId, String>,
    val data: Map<WorkspaceId, WorkspaceData>,
    val profile: Profile,
    val signature: SavedSignature?,
    val appPreferences: AppPreferences,
    val notificationPreferences: NotificationPreferences,
    val webSignIn: WebSignInData,
    /** Set once a change code was e-mailed, so [SignatureRepository.save] can check it. */
    val signatureCodeSent: Boolean = false,
    val simulatedNotifications: Int = 0,
) {
    val activeWorkspaceId: WorkspaceId? get() = (session as? Session.Active)?.workspace?.id

    /** Data of the active workspace; empty before one is chosen. */
    val ws: WorkspaceData get() = activeWorkspaceId?.let { data[it] } ?: WorkspaceData()

    val me: Person?
        get() = when (val s = session) {
            is Session.Active -> s.user
            is Session.NeedsWorkspace -> s.user
            Session.SignedOut -> null
        }
}
