# Domain API (core:domain)

Generated from the source on the day the domain was written, then edited by hand below. If this file and the source disagree, the source wins; tell the lead. All packages are under `com.edmsplus.mobile.core.domain` (ids and common types in the root, the rest in the sub-package named in the heading). `DataResult`, `DataError`, `LoadState` come from `core:common`.

## Conventions

- Observed data is `Flow<LoadState<T>>`: `Loading` (only when the fake has latency), then `Content(value)` or `Failed(error)`. A flow stays open and re-emits when the store changes, so a screen never has to refresh after an action.
- One-shot actions are `suspend fun ...: DataResult<T>` with `Success(value)` or `Failure(error)`.
- `DataError.Validation(fields)` carries one message per field name; the field names are listed in the doc comments below.
- `Empty` scenario: lists come back empty and counts are zero, but a single item opened by id still loads.
- Ids are `@JvmInline value class`. Use `.value` to put them in a route.
- Counts never depend on the search text or filter chips; items do.


## Ids

```kotlin
/*
 * Typed ids. The API uses UUID strings for items and numbers for tenants, users and departments;
 * ASSUMPTION(api): the same split here. Navigation keys carry the raw `value` as a String.
 */

/** Tenant number. Also what the user sees as "Organization ID". */
@JvmInline value class WorkspaceId(val value: Long)

@JvmInline value class UserNo(val value: Long)

@JvmInline value class DepartmentId(val value: Long)

@JvmInline value class RoleNo(val value: Long)

@JvmInline value class InvitationId(val value: String)

@JvmInline value class JoinRequestId(val value: String)

@JvmInline value class FolderId(val value: String) {
    companion object {
        /** The synthetic top level of "Documents". Pass it wherever a folder id is expected. */
        val Root = FolderId("root")
    }
}

@JvmInline value class FileId(val value: String)

@JvmInline value class VersionId(val value: String)

@JvmInline value class WorkflowId(val value: String)

@JvmInline value class MemoId(val value: String)

@JvmInline value class DraftId(val value: String)

@JvmInline value class LetterId(val value: String)

@JvmInline value class CircularId(val value: String)

@JvmInline value class TaskId(val value: String)

@JvmInline value class CommentId(val value: String)

@JvmInline value class NotificationId(val value: String)

@JvmInline value class ConversationId(val value: String)

@JvmInline value class MessageId(val value: String)

@JvmInline value class EventId(val value: String)

@JvmInline value class MeetingId(val value: String)

@JvmInline value class MeetingActionId(val value: String)

@JvmInline value class TeamId(val value: String)

@JvmInline value class DelegationId(val value: String)

@JvmInline value class DeletedItemId(val value: String)

@JvmInline value class SignInRequestId(val value: String)

@JvmInline value class DeviceId(val value: String)

@JvmInline value class AssistantMessageId(val value: String)
```

## Shared types

```kotlin
/**
 * Binary content that does not depend on a platform. [Bytes] is what core:platform renderers take;
 * [Reference] is a platform URI (content://, file://) that only core:platform can open.
 */
sealed interface FileContent {
    class Bytes(val bytes: ByteArray, val mimeType: String) : FileContent {
        override fun equals(other: Any?) = other is Bytes && mimeType == other.mimeType && bytes.contentEquals(other.bytes)
        override fun hashCode() = 31 * mimeType.hashCode() + bytes.contentHashCode()
        override fun toString() = "Bytes(${bytes.size} bytes, $mimeType)"
    }

    data class Reference(val uri: String, val mimeType: String?) : FileContent
}

/** A message body split for rendering. Plain text is converted with [parseBody]. */
sealed interface BodyBlock {
    data class Paragraph(val text: String) : BodyBlock

    data class Bullets(val items: List<String>) : BodyBlock
}

/** Blank lines separate paragraphs; lines starting with "- " form a bullet list. */
fun parseBody(text: String): List<BodyBlock> {
    val blocks = mutableListOf<BodyBlock>()
    val paragraph = StringBuilder()
    val bullets = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraph.isNotBlank()) blocks += BodyBlock.Paragraph(paragraph.toString().trim())
        paragraph.clear()
    }

    fun flushBullets() {
        if (bullets.isNotEmpty()) blocks += BodyBlock.Bullets(bullets.toList())
        bullets.clear()
    }
    for (line in text.lines()) {
        val trimmed = line.trim()
        when {
            trimmed.startsWith("- ") -> {
                flushParagraph()
                bullets += trimmed.removePrefix("- ").trim()
            }
            trimmed.isEmpty() -> {
                flushParagraph()
                flushBullets()
            }
            else -> {
                flushBullets()
                if (paragraph.isNotEmpty()) paragraph.append(' ')
                paragraph.append(trimmed)
            }
        }
    }
    flushParagraph()
    flushBullets()
    return blocks
}

fun List<BodyBlock>.plainText(): String = joinToString("\n") { block ->
    when (block) {
        is BodyBlock.Paragraph -> block.text
        is BodyBlock.Bullets -> block.items.joinToString("\n") { "- $it" }
    }
}

/** A file shown as an attachment (memo, letter, workflow, message). Open it with `Preview(fileId.value)`. */
data class Attachment(val fileId: FileId, val name: String, val kind: FileKind, val sizeBytes: Long)

data class Comment(val id: CommentId, val author: Person, val text: String, val at: Instant)

/** Where tapping an item leads. Features map these to navigation keys; ids are passed as `value` strings. */
sealed interface ItemTarget {
    data class Workflow(val id: WorkflowId) : ItemTarget
    data class Memo(val id: MemoId) : ItemTarget
    data class Letter(val id: LetterId) : ItemTarget
    data class Circular(val id: CircularId) : ItemTarget
    data class Task(val id: TaskId) : ItemTarget
    data class File(val id: FileId) : ItemTarget
    data class Folder(val id: FolderId) : ItemTarget
    data class Meeting(val id: MeetingId) : ItemTarget
    data class Event(val id: EventId) : ItemTarget
    data class Conversation(val id: ConversationId) : ItemTarget
    data class WebSignIn(val id: SignInRequestId) : ItemTarget
}
```

## People and directory

```kotlin
data class Person(
    val userNo: UserNo,
    val name: String,
    val email: String,
    val jobTitle: String,
    val department: String,
    val departmentId: DepartmentId,
    /** Picks the avatar colour so the same person always looks the same. */
    val avatarSeed: Int,
) {
    val firstName: String get() = name.substringBefore(' ')
    val initials: String
        get() = name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
}

data class Department(val id: DepartmentId, val name: String, val memberCount: Int)

/** A workflow or delegation role, for example "Head of Finance". */
data class Role(val roleNo: RoleNo, val name: String)

interface DirectoryRepository {
    /** People of the active workspace, sorted by name. [query] matches name, e-mail and job title. */
    fun people(query: String = "", departmentId: DepartmentId? = null): Flow<LoadState<List<Person>>>

    fun departments(): Flow<LoadState<List<Department>>>

    fun roles(): Flow<LoadState<List<Role>>>

    suspend fun person(userNo: UserNo): DataResult<Person>
}
```

## Session, workspaces, invitations

```kotlin
enum class WorkspaceRole { ADMIN, NORMAL }

data class Workspace(val id: WorkspaceId, val name: String, val role: WorkspaceRole, val memberCount: Int)

sealed interface Session {
    data object SignedOut : Session

    /** Signed in, no workspace chosen yet (Select workspace screen). */
    data class NeedsWorkspace(val user: Person) : Session

    data class Active(val user: Person, val workspace: Workspace) : Session
}

/** Whose work is on screen. Anything kept in memory beyond one screen is a `SessionBound`. */
data class SessionOwner(val user: UserNo, val workspace: WorkspaceId)

val Session.owner: SessionOwner?

/** Bind app-wide holders of user data as this too. The shell calls it on every change of owner, sign-out included. */
interface SessionBound { fun onOwnerChanged(from: SessionOwner?, to: SessionOwner?) }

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
```

## Documents: models

```kotlin
enum class FileKind {
    PDF, WORD, EXCEL, POWERPOINT, IMAGE, ARCHIVE, TEXT, OTHER;

    /** How the preview screen shows this kind. Office files are not previewed in the app. */
    val previewMode: PreviewMode
        get() = when (this) {
            PDF -> PreviewMode.PDF
            IMAGE -> PreviewMode.IMAGE
            TEXT -> PreviewMode.TEXT
            else -> PreviewMode.EXTERNAL
        }

    companion object {
        fun fromFileName(name: String): FileKind = when (name.substringAfterLast('.', "").lowercase()) {
            "pdf" -> PDF
            "doc", "docx", "rtf", "odt" -> WORD
            "xls", "xlsx", "csv" -> EXCEL
            "ppt", "pptx" -> POWERPOINT
            "png", "jpg", "jpeg", "gif", "webp", "heic" -> IMAGE
            "zip", "rar", "7z", "tar", "gz" -> ARCHIVE
            "txt", "md", "log" -> TEXT
            else -> OTHER
        }
    }
}

enum class PreviewMode { PDF, IMAGE, TEXT, EXTERNAL }

enum class AccessLevel { VIEW, EDIT, OWNER }

/** What the user may do with an item. Actions without permission are hidden, not greyed. */
data class ItemPermissions(
    val access: AccessLevel,
    /** Rename, move, upload into, create folders inside. */
    val canEdit: Boolean,
    val canDelete: Boolean,
    val canShare: Boolean,
    val canCopyLink: Boolean,
    val canDownload: Boolean,
) {
    companion object {
        val Owner = ItemPermissions(AccessLevel.OWNER, true, true, true, true, true)
        val Editor = ItemPermissions(AccessLevel.EDIT, true, true, true, true, true)
        val Viewer = ItemPermissions(AccessLevel.VIEW, false, false, false, false, true)
    }
}

data class Folder(
    val id: FolderId,
    val name: String,
    /** Null only for [FolderId.Root]. */
    val parentId: FolderId?,
    val modifiedAt: Instant,
    val modifiedBy: Person,
    /** Direct children (folders plus files), computed from the data. */
    val itemCount: Int,
    val permissions: ItemPermissions,
)

data class FileItem(
    val id: FileId,
    /** Full file name with extension. */
    val name: String,
    val kind: FileKind,
    val sizeBytes: Long,
    /** Null for attachments of memos, letters and workflows: they are not part of the folder tree. */
    val folderId: FolderId?,
    val createdAt: Instant,
    val modifiedAt: Instant,
    val modifiedBy: Person,
    val owner: Person,
    /** Current version number, starting at 1. */
    val version: Int,
    val permissions: ItemPermissions,
) {
    val extension: String get() = name.substringAfterLast('.', "")
}

data class Breadcrumb(val folderId: FolderId, val name: String)

enum class SortBy { NAME, MODIFIED, SIZE }

enum class SortDirection { ASCENDING, DESCENDING }

enum class ItemFilter { ALL, FOLDERS, FILES }

/**
 * One folder level. [folders] and [files] follow the requested [ItemFilter]; [folderCount] and [fileCount]
 * are always the unfiltered totals for the chips. [breadcrumbs] run from the first folder below Documents
 * to the current one (empty at the root). Folders sort by name when sorting by size.
 */
data class FolderContent(
    val folder: Folder,
    val breadcrumbs: List<Breadcrumb>,
    val folders: List<Folder>,
    val files: List<FileItem>,
    val folderCount: Int,
    val fileCount: Int,
)

data class FileDetail(val file: FileItem, val location: List<Breadcrumb>)

data class FileVersion(
    val id: VersionId,
    val number: Int,
    val createdAt: Instant,
    val createdBy: Person,
    val note: String?,
    val sizeBytes: Long,
    val isCurrent: Boolean,
)

enum class ActivityKind { UPLOADED, VERSION_ADDED, RENAMED, MOVED, COPIED, VIEWED, SHARED, RESTORED, DELETED }

data class FileActivity(val id: String, val at: Instant, val actor: Person, val kind: ActivityKind, val text: String)

sealed interface ItemRef {
    val raw: String

    data class Folder(val id: FolderId) : ItemRef {
        override val raw: String get() = id.value
    }

    data class File(val id: FileId) : ItemRef {
        override val raw: String get() = id.value
    }
}

/** Something to upload. [content] comes from core:platform (picker, camera, scanner). */
data class UploadItem(val name: String, val sizeBytes: Long, val mimeType: String?, val content: FileContent)

sealed interface UploadState {
    /** [fraction] runs 0..1. */
    data class Progress(val fraction: Float) : UploadState

    data class Done(val file: FileItem) : UploadState

    /** Terminal. Names containing "fail" end like this in the demo. */
    data class Failed(val error: DataError) : UploadState
}

/** Result of asking "can these items go into this folder?" for the folder picker. */
sealed interface DestinationCheck {
    data object Allowed : DestinationCheck
    data object SameFolder : DestinationCheck
    data object InsideItself : DestinationCheck
    data object NoPermission : DestinationCheck
}

sealed interface FilePreview {
    data class Pdf(val content: FileContent.Bytes) : FilePreview
    data class Image(val content: FileContent.Bytes) : FilePreview
    data class Text(val text: String) : FilePreview

    /** Office files and others: offer Open in and Download. */
    data class External(val kind: FileKind) : FilePreview
}

data class AccessEntry(val person: Person, val access: AccessLevel)

/** [linkUnavailableReason] is set when the user may not copy the link (button disabled with this text). */
data class ShareInfo(val link: String?, val linkUnavailableReason: String?, val people: List<AccessEntry>)
```

## Documents: repositories, search, name rules

```kotlin
/**
 * Observed reads are `Flow<LoadState<T>>`: they emit `Loading` (when the call is slow), then `Content`,
 * and keep emitting `Content` as the data changes. One-shot actions are `suspend` and return [DataResult].
 */
interface DocumentsRepository {
    /** [FolderId.Root] gives the top level. `NotFound` shows as `Failed(NotFound)`. */
    fun folder(
        id: FolderId,
        sortBy: SortBy = SortBy.NAME,
        direction: SortDirection = SortDirection.ASCENDING,
        filter: ItemFilter = ItemFilter.ALL,
    ): Flow<LoadState<FolderContent>>

    /** Most recently modified or uploaded files, newest first. */
    fun recentFiles(limit: Int = 5): Flow<LoadState<List<FileItem>>>

    fun file(id: FileId): Flow<LoadState<FileDetail>>

    fun versions(id: FileId): Flow<LoadState<List<FileVersion>>>

    fun activity(id: FileId): Flow<LoadState<List<FileActivity>>>

    /** Uploads one file. Cancel by cancelling the collection. A completed upload shows in the folder and in recent files. */
    fun upload(item: UploadItem, destination: FolderId): Flow<UploadState>

    /** `Validation(name)` when [ItemNames] rejects the name; `Forbidden` without edit permission in [parent]. */
    suspend fun createFolder(parent: FolderId, name: String): DataResult<Folder>

    suspend fun rename(item: ItemRef, newName: String): DataResult<Unit>

    suspend fun move(items: List<ItemRef>, destination: FolderId): DataResult<Unit>

    /** Copies get "(copy)" added when the name exists in the destination. */
    suspend fun copy(items: List<ItemRef>, destination: FolderId): DataResult<Unit>

    /** Moves to the recycle bin. The deleted item's id is `DeletedItemId(ref.raw)`. */
    suspend fun delete(items: List<ItemRef>): DataResult<Unit>

    /** The snackbar Undo of [delete]. */
    suspend fun undoDelete(items: List<ItemRef>): DataResult<Unit>

    /** For the folder picker. An empty [items] list asks only about permission (upload destination). */
    suspend fun checkDestination(items: List<ItemRef>, destination: FolderId): DestinationCheck

    /** Content for the preview screen. [versionId] null means the current version. */
    suspend fun previewOf(fileId: FileId, versionId: VersionId? = null): DataResult<FilePreview>

    /** Raw bytes for sharing or downloading. */
    suspend fun content(fileId: FileId, versionId: VersionId? = null): DataResult<FileContent.Bytes>

    suspend fun shareInfo(fileId: FileId): DataResult<ShareInfo>
}

enum class SearchScope { ALL, FILES, FOLDERS, TEXT }

enum class SearchKind { ANY, PDF, WORD, EXCEL, IMAGE }

/** [nameMatches] are index ranges in the name to highlight. [path] reads "Finance / Budgets". */
data class FolderHit(val folder: Folder, val path: String, val nameMatches: List<IntRange>)

data class FileHit(val file: FileItem, val path: String, val nameMatches: List<IntRange>)

/** A match inside a document's text. [page] starts at 1. */
data class TextHit(
    val file: FileItem,
    val path: String,
    val page: Int,
    val snippet: String,
    val snippetMatches: List<IntRange>,
)

data class SearchResults(
    val query: String,
    val folders: List<FolderHit>,
    val files: List<FileHit>,
    val textHits: List<TextHit>,
) {
    val isEmpty: Boolean get() = folders.isEmpty() && files.isEmpty() && textHits.isEmpty()
}

interface SearchRepository {
    /**
     * A blank query gives empty results. [SearchScope.ALL] searches names and text; [kind] filters files
     * and text hits (folders are hidden for any kind other than ANY). The caller debounces.
     */
    fun search(query: String, scope: SearchScope = SearchScope.ALL, kind: SearchKind = SearchKind.ANY): Flow<LoadState<SearchResults>>

    /** Newest first, at most 10. */
    fun recentSearches(): Flow<List<String>>

    suspend fun addRecent(query: String)

    suspend fun removeRecent(query: String)

    suspend fun clearRecent()
}

enum class NameError { EMPTY, TOO_LONG, INVALID_CHARACTERS, DUPLICATE }

/** Folder and file name rules (B3). The repositories use the same function, so UI and data agree. */
object ItemNames {
    const val MAX_LENGTH = 120
    const val FORBIDDEN_CHARACTERS = "/\\:*?\"<>|"

    /** [siblings] are the names already in the folder (case-insensitive match). Returns the first problem or null. */
    fun validate(name: String, siblings: Collection<String>): NameError? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> NameError.EMPTY
            trimmed.length > MAX_LENGTH -> NameError.TOO_LONG
            trimmed.any { it in FORBIDDEN_CHARACTERS } -> NameError.INVALID_CHARACTERS
            siblings.any { it.trim().equals(trimmed, ignoreCase = true) } -> NameError.DUPLICATE
            else -> null
        }
    }

    fun message(error: NameError): String = when (error) {
        NameError.EMPTY -> "Enter a name"
        NameError.TOO_LONG -> "Use $MAX_LENGTH characters or fewer"
        NameError.INVALID_CHARACTERS -> "A name can't contain $FORBIDDEN_CHARACTERS"
        NameError.DUPLICATE -> "That name is already used here"
    }
}
```

## Workflows

```kotlin
enum class WorkflowType { APPROVAL, ESIGN }

/** Values follow the API where documented. `OVERDUE` is derived: an open workflow past its due time. */
enum class WorkflowStatus {
    DRAFT, PENDING, IN_PROGRESS, SENT_BACK, OVERDUE, COMPLETED, REJECTED, CANCELLED;

    val isOpen: Boolean get() = this == PENDING || this == IN_PROGRESS || this == SENT_BACK || this == OVERDUE
}

enum class WorkflowPriority { LOW, MEDIUM, HIGH }

enum class CompletionRule { ANY, ALL }

enum class StageState { UPCOMING, ACTIVE, COMPLETED, REJECTED }

enum class ActorDecision { PENDING, APPROVED, REJECTED, SENT_BACK, DELEGATED, SIGNED }

data class StageActor(
    val person: Person,
    val decision: ActorDecision,
    val decidedAt: Instant?,
    val comment: String?,
)

data class WorkflowStage(
    /** Starts at 1. */
    val no: Int,
    val name: String,
    val slaHours: Int,
    val completionRule: CompletionRule,
    val state: StageState,
    val actors: List<StageActor>,
    val startedAt: Instant?,
)

data class WorkflowAttachment(
    val file: Attachment,
    val needsSignature: Boolean,
    val signed: Boolean,
)

enum class WorkflowEventKind { CREATED, SUBMITTED, APPROVED, REJECTED, SENT_BACK, DELEGATED, SIGNED, COMMENTED, COMPLETED, CANCELLED }

data class WorkflowEvent(
    val id: String,
    val at: Instant,
    val actor: Person,
    val kind: WorkflowEventKind,
    val text: String,
)

/** What the signed-in user is to this workflow. */
data class WorkflowViewer(
    /** It is the user's turn: show the action bar and the "needed" banner. */
    val awaitingAction: Boolean,
    val isOwner: Boolean,
    /** The user already acted on an earlier stage. */
    val hasActed: Boolean,
)

data class Workflow(
    val id: WorkflowId,
    val reference: String,
    val title: String,
    val type: WorkflowType,
    val status: WorkflowStatus,
    val priority: WorkflowPriority,
    val department: String,
    val owner: Person,
    val createdAt: Instant,
    val dueAt: Instant?,
    val description: String,
    val stages: List<WorkflowStage>,
    val attachments: List<WorkflowAttachment>,
    /** Newest first. */
    val events: List<WorkflowEvent>,
    val viewer: WorkflowViewer,
) {
    /** The stage being worked on, null when finished or not started. */
    val currentStage: WorkflowStage? get() = stages.firstOrNull { it.state == StageState.ACTIVE }

    val documentsNeedingMySignature: List<WorkflowAttachment>
        get() = if (viewer.awaitingAction) attachments.filter { it.needsSignature && !it.signed } else emptyList()
}

enum class WorkflowScope { MY_ACTION, PASSED_THROUGH_ME, SENT_BACK, COMPLETED, CREATED_BY_ME, ALL_INVOLVED }

/** Filter sheet. Empty sets mean "any". */
data class WorkflowFilter(
    val statuses: Set<WorkflowStatus> = emptySet(),
    val priorities: Set<WorkflowPriority> = emptySet(),
    val types: Set<WorkflowType> = emptySet(),
    val departments: Set<String> = emptySet(),
) {
    val activeCount: Int
        get() = listOf(statuses, priorities, types, departments).count { it.isNotEmpty() }
}

/** [counts] are per scope for the chips, ignoring [WorkflowFilter] and the search query. */
data class WorkflowList(val items: List<Workflow>, val counts: Map<WorkflowScope, Int>)

data class SignaturePlacement(
    /** Starts at 1. */
    val page: Int,
    /** Fractions 0..1 of the page, origin top-left. */
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
) {
    val isValid: Boolean
        get() = page >= 1 && x in 0f..1f && y in 0f..1f && width > 0f && height > 0f && width <= 1f && height <= 1f &&
            x + width <= 1.0001f && y + height <= 1.0001f
}

data class SignatureOptions(val includeName: Boolean = true, val includeDate: Boolean = true)

/** The decision on the user's stage (API: `POST /workflows/{id}/stages/{no}/action`). */
sealed interface StageDecision {
    val comment: String?

    data class Approve(override val comment: String? = null) : StageDecision

    /** The API makes the comment optional; the app requires it. ASSUMPTION(product). */
    data class Reject(override val comment: String) : StageDecision

    /** [toStage] must be at least 1 and lower than the current stage; the comment is required. */
    data class SendBack(val toStage: Int, override val comment: String) : StageDecision

    data class Delegate(val to: UserNo, override val comment: String? = null) : StageDecision
}

/** Field errors for [decision], keyed `comment`, `toStage` or `to`. Empty means valid. Used by the repository too. */
fun StageDecision.validate(currentStageNo: Int, me: UserNo): Map<String, String> = buildMap {
    when (val d = this@validate) {
        is StageDecision.Approve -> Unit
        is StageDecision.Reject -> if (d.comment.isBlank()) put("comment", "Say why you are rejecting")
        is StageDecision.SendBack -> {
            if (d.toStage < 1 || d.toStage >= currentStageNo) put("toStage", "Choose an earlier stage")
            if (d.comment.isBlank()) put("comment", "Explain what needs to change")
        }
        is StageDecision.Delegate -> if (d.to == me) put("to", "You can't delegate to yourself")
    }
}

/** The API's SEND_BACK is not available on the first stage. */
fun Workflow.canSendBack(): Boolean = (currentStage?.no ?: 1) > 1

interface WorkflowRepository {
    /** Scope semantics are listed in docs/domain-api.md. [query] matches title, reference and department. */
    fun workflows(
        scope: WorkflowScope,
        query: String = "",
        filter: WorkflowFilter = WorkflowFilter(),
    ): Flow<LoadState<WorkflowList>>

    fun workflow(id: WorkflowId): Flow<LoadState<Workflow>>

    /**
     * Acts on the user's turn. Failures: `Validation` (see [validate]), `Forbidden` when it is not the
     * user's turn, `Conflict` when the workflow changed meanwhile (the seeded Conflict workflow does this
     * once, then reflects the other approver's decision).
     */
    suspend fun act(id: WorkflowId, stageNo: Int, decision: StageDecision): DataResult<Workflow>

    /**
     * Signs one document with the saved signature, or with [oneTimeSignature] when it is given (the user chose
     * "Use once"; nothing is saved and no saved signature is needed). ASSUMPTION(api): the real API accepts
     * a signature image with the sign call. Fails with `Validation(signature)` when there is no usable
     * signature (none saved and none given, or a drawing with no strokes) and `Validation(placement)` for a
     * bad [placement]. When the last document the user must sign is signed,
     * the user's stage is approved automatically (the API treats signing and approving as separate calls;
     * the app presents them as one). ASSUMPTION(api).
     */
    suspend fun signDocument(
        id: WorkflowId,
        fileId: FileId,
        placement: SignaturePlacement,
        options: SignatureOptions = SignatureOptions(),
        oneTimeSignature: SignatureArtwork? = null,
    ): DataResult<Workflow>
}
```

## Memos

```kotlin
/** API values: `low`, `normal`, `high`, `urgent`. */
enum class MemoPriority { LOW, NORMAL, HIGH, URGENT }

/** What the sender asks of recipients. READ needs nothing from the user. */
enum class RequiredResponse { READ, ACKNOWLEDGE, FEEDBACK }

data class MemoResponse(val text: String, val at: Instant)

/** One recipient's progress on a memo the user sent. */
data class RecipientStatus(
    val person: Person,
    val readAt: Instant?,
    val acknowledgedAt: Instant?,
    val respondedAt: Instant?,
)

data class Memo(
    val id: MemoId,
    /** For example `MEM/OPS/2026/041`. */
    val reference: String,
    val subject: String,
    val body: List<BodyBlock>,
    /** First sentence of the body, for list rows. */
    val preview: String,
    val sender: Person,
    val to: List<Person>,
    val cc: List<Person>,
    /** "Through" line of formal memos; usually empty. */
    val thru: List<Person>,
    val sentAt: Instant,
    val priority: MemoPriority,
    val requiredResponse: RequiredResponse,
    /** When the response is due; null when [requiredResponse] is READ. */
    val responseDueAt: Instant?,
    val sentByMe: Boolean,
    val readAt: Instant?,
    val acknowledgedAt: Instant?,
    val response: MemoResponse?,
    val attachments: List<Attachment>,
    val comments: List<Comment>,
    /** Only for memos sent by the user: read and acknowledgement progress per recipient. */
    val recipients: List<RecipientStatus>,
    /** The memo as a PDF; open with `Preview(pdfFileId.value)`. */
    val pdfFileId: FileId,
) {
    val isUnread: Boolean get() = !sentByMe && readAt == null

    /** The user still has to acknowledge or reply. */
    val needsAction: Boolean
        get() = !sentByMe && when (requiredResponse) {
            RequiredResponse.READ -> false
            RequiredResponse.ACKNOWLEDGE -> acknowledgedAt == null
            RequiredResponse.FEEDBACK -> response == null
        }

    val readCount: Int get() = recipients.count { it.readAt != null }
}

enum class MemoFilter { INBOX, UNREAD, NEEDS_ACTION, SENT }

/** [hasMore] is true while [total] exceeds [items]; ask again with a larger `limit`. */
data class MemoPage(val items: List<Memo>, val total: Int, val hasMore: Boolean)

data class MemoCounts(val unread: Int, val needsAction: Int, val drafts: Int)

data class DraftAttachment(val fileId: FileId, val name: String, val sizeBytes: Long)

/** A memo being written. [toDepartments] expand to all members of those departments. */
data class MemoDraft(
    val id: DraftId,
    val toPeople: List<UserNo> = emptyList(),
    val toDepartments: List<DepartmentId> = emptyList(),
    val cc: List<UserNo> = emptyList(),
    val subject: String = "",
    /** Plain text; blank lines separate paragraphs and lines starting "- " are bullets. */
    val message: String = "",
    val attachments: List<DraftAttachment> = emptyList(),
    val priority: MemoPriority = MemoPriority.NORMAL,
    val requiredResponse: RequiredResponse = RequiredResponse.READ,
    /** Required (1..720) when [requiredResponse] is not READ. */
    val respondWithinHours: Int? = null,
    val updatedAt: Instant? = null,
) {
    val isBlank: Boolean
        get() = toPeople.isEmpty() && toDepartments.isEmpty() && subject.isBlank() && message.isBlank() && attachments.isEmpty()
}

interface MemoRepository {
    /** Newest first. [query] matches subject, sender and body. Drafts are separate: see [drafts]. */
    fun memos(filter: MemoFilter, query: String = "", limit: Int = 30): Flow<LoadState<MemoPage>>

    fun counts(): Flow<LoadState<MemoCounts>>

    fun memo(id: MemoId): Flow<LoadState<Memo>>

    fun drafts(): Flow<LoadState<List<MemoDraft>>>

    /** Opening a memo calls this. Also marks the related notification read. */
    suspend fun markRead(id: MemoId): DataResult<Unit>

    suspend fun markUnread(id: MemoId): DataResult<Unit>

    /** `Validation(id)` unless the memo asks for acknowledgement. */
    suspend fun acknowledge(id: MemoId): DataResult<Unit>

    /** Feedback memos only; `Validation(text)` when blank. */
    suspend fun respond(id: MemoId, text: String): DataResult<Unit>

    suspend fun comment(id: MemoId, text: String): DataResult<Comment>

    /** Creates or updates by id (autosave). A blank draft is not stored. */
    suspend fun saveDraft(draft: MemoDraft): DataResult<MemoDraft>

    suspend fun draft(id: DraftId): DataResult<MemoDraft>

    suspend fun discardDraft(id: DraftId): DataResult<Unit>

    /** People the memo would reach, for "Send to 12 people?". Departments are expanded; duplicates and the sender removed. */
    suspend fun resolveRecipients(draft: MemoDraft): DataResult<List<Person>>

    /** Validates (`to`, `subject`, `message`, `respondWithinHours`), sends, deletes the draft. */
    suspend fun send(draft: MemoDraft): DataResult<Memo>
}
```

## Letters and circulars

```kotlin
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
```

## Tasks

```kotlin
/** ASSUMPTION(api): the API sends `urgent|high|normal|low`; P1 is urgent, P4 low. */
enum class TaskPriority { P1, P2, P3, P4 }

/** ASSUMPTION(api): the collection documents `todo`; the others are guesses. */
enum class TaskStatus { TODO, IN_PROGRESS, DONE }

/** The item a task was created from, shown as "Linked item". */
data class LinkedItem(val target: ItemTarget, val title: String)

data class Task(
    val id: TaskId,
    val title: String,
    val description: String,
    val startAt: Instant?,
    val dueAt: Instant?,
    val allDay: Boolean,
    val priority: TaskPriority,
    val status: TaskStatus,
    val assignees: List<Person>,
    val creator: Person,
    val createdAt: Instant,
    val completedAt: Instant?,
    val linkedItem: LinkedItem?,
    val comments: List<Comment>,
) {
    val isDone: Boolean get() = status == TaskStatus.DONE
}

enum class TaskView { TODAY, UPCOMING, ALL, COMPLETED }

enum class TaskAssignment { EVERYONE, ASSIGNED_TO_ME, CREATED_BY_ME }

/** "4 due, 1 overdue": [dueToday] counts open tasks due today, [overdue] open tasks due before today. */
data class TaskSummary(val dueToday: Int, val overdue: Int)

/**
 * [items] are already filtered by view, assignment and query. Order: TODAY lists overdue first, then by
 * due time; UPCOMING by due time; ALL open tasks by due time (no due date last) then completed; COMPLETED newest first.
 * The month view uses [TaskView.ALL] and places tasks by `dueAt`.
 */
data class TaskList(val items: List<Task>, val summary: TaskSummary)

data class TaskDraft(
    val title: String = "",
    val description: String = "",
    val assignees: List<UserNo> = emptyList(),
    val startAt: Instant? = null,
    val dueAt: Instant? = null,
    val allDay: Boolean = false,
    val priority: TaskPriority = TaskPriority.P3,
    val linkedItem: LinkedItem? = null,
)

interface TaskRepository {
    /** Pass [TaskAssignment.EVERYONE] to see all tasks of the workspace the user can see. */
    fun tasks(
        view: TaskView,
        assignment: TaskAssignment = TaskAssignment.EVERYONE,
        query: String = "",
    ): Flow<LoadState<TaskList>>

    fun task(id: TaskId): Flow<LoadState<Task>>

    /** `Validation`: `title` required, `dueAt` must not be before `startAt`. No assignees means the user. */
    suspend fun create(draft: TaskDraft): DataResult<Task>

    suspend fun update(id: TaskId, draft: TaskDraft): DataResult<Task>

    suspend fun complete(id: TaskId): DataResult<Unit>

    /** Undo of [complete]. */
    suspend fun reopen(id: TaskId): DataResult<Unit>

    suspend fun delete(id: TaskId): DataResult<Unit>

    suspend fun comment(id: TaskId, text: String): DataResult<Comment>
}
```

## Home and badges

```kotlin
enum class NeedsActionKind { WORKFLOW, MEMO, LETTER, CIRCULAR }

/** The verb on the row. */
enum class ActionRequired { APPROVE, SIGN, ACKNOWLEDGE, REPLY }

enum class ActionBucket { OVERDUE, TODAY, LATER }

data class NeedsActionItem(
    /** Unique across kinds, safe as a list key. */
    val key: String,
    val kind: NeedsActionKind,
    val title: String,
    val fromName: String,
    val department: String,
    val dueAt: Instant?,
    val required: ActionRequired,
    val bucket: ActionBucket,
    val target: ItemTarget,
)

/**
 * [items] are ordered overdue first, then soonest due, then items without a due time; at most `limit` of them.
 * [total] and [countsByKind] ignore the limit and the kind filter.
 */
data class NeedsActionList(val items: List<NeedsActionItem>, val total: Int, val countsByKind: Map<NeedsActionKind, Int>)

/**
 * [approvals] workflows awaiting the user; [unreadMemos] unread inbox memos; [tasksToday] and [overdue]
 * count open tasks assigned to the user, each task in only one of them, like `TaskSummary`.
 */
data class HomeCounters(val approvals: Int, val unreadMemos: Int, val tasksToday: Int, val overdue: Int)

/** Each flow loads and fails on its own so Home sections are independent. */
interface HomeRepository {
    fun needsAction(kind: NeedsActionKind? = null, limit: Int? = null): Flow<LoadState<NeedsActionList>>

    fun counters(): Flow<LoadState<HomeCounters>>

    /** Open tasks assigned to the user due today or earlier, soonest first. Complete one with `TaskRepository.complete`. */
    fun todaysTasks(limit: Int = 4): Flow<LoadState<List<Task>>>
}

/** Numbers for tab and bell badges. Zero when nothing is unread. */
data class BadgeCounts(
    /** Items that need the user's action (Home tab). */
    val home: Int,
    /** Unread memos, letters and circulars (Inbox tab). */
    val inbox: Int,
    val unreadMemos: Int,
    val unreadLetters: Int,
    val unreadCirculars: Int,
    /** Bell. */
    val notifications: Int,
    /** Unread chat messages (top bar icon in Inbox). */
    val messages: Int,
    /** Workflows awaiting the user (Work tab). */
    val workflowsAwaiting: Int,
)

interface BadgeRepository {
    fun counts(): Flow<BadgeCounts>
}
```

## Notifications

```kotlin
enum class NotificationKind { APPROVAL, WORKFLOW_UPDATE, MEMO, LETTER, CIRCULAR, TASK, MENTION, MEETING, WEB_SIGN_IN, SYSTEM }

data class Notification(
    val id: NotificationId,
    val kind: NotificationKind,
    val title: String,
    val body: String,
    val at: Instant,
    val read: Boolean,
    /** Where tapping leads; null for plain information. */
    val target: ItemTarget?,
)

interface NotificationRepository {
    /** Newest first. */
    fun notifications(): Flow<LoadState<List<Notification>>>

    fun unreadCount(): Flow<Int>

    suspend fun markRead(id: NotificationId): DataResult<Unit>

    suspend fun markUnread(id: NotificationId): DataResult<Unit>

    suspend fun markAllRead(): DataResult<Unit>
}
```

## Messages

```kotlin
enum class ConversationKind { DIRECT, GROUP }

enum class MessageStatus { SENDING, SENT, READ, FAILED }

data class Reaction(val emoji: String, val by: List<UserNo>, val byMe: Boolean)

data class MessageQuote(val messageId: MessageId, val senderName: String, val text: String)

data class Message(
    val id: MessageId,
    val conversationId: ConversationId,
    val sender: Person,
    val fromMe: Boolean,
    /** Empty when [deleted]. */
    val text: String,
    val sentAt: Instant,
    val editedAt: Instant?,
    val deleted: Boolean,
    val status: MessageStatus,
    val replyTo: MessageQuote?,
    val reactions: List<Reaction>,
    val attachments: List<Attachment>,
)

data class Conversation(
    val id: ConversationId,
    val kind: ConversationKind,
    /** The other person's name for direct chats; the group name otherwise. */
    val title: String,
    /** All members including the user. */
    val members: List<Person>,
    val lastMessageText: String?,
    val lastActivityAt: Instant,
    val unreadCount: Int,
    val muted: Boolean,
)

interface ConversationRepository {
    /** Most recent activity first. [query] matches title and last message. */
    fun conversations(query: String = ""): Flow<LoadState<List<Conversation>>>

    fun conversation(id: ConversationId): Flow<LoadState<Conversation>>

    /** Oldest first, the whole history. */
    fun messages(id: ConversationId): Flow<LoadState<List<Message>>>

    /**
     * Sends a message. It appears as SENDING, then SENT. Text containing "fail" ends FAILED (use [retry]).
     * A simulated reply arrives a moment later; the conversation counts it unread until [markRead].
     */
    suspend fun send(id: ConversationId, text: String, replyTo: MessageId? = null, attachments: List<FileId> = emptyList()): DataResult<Message>

    suspend fun retry(conversationId: ConversationId, messageId: MessageId): DataResult<Message>

    /** Own messages only; `Forbidden` otherwise. */
    suspend fun edit(conversationId: ConversationId, messageId: MessageId, text: String): DataResult<Unit>

    suspend fun delete(conversationId: ConversationId, messageId: MessageId): DataResult<Unit>

    /** Toggles the user's reaction. */
    suspend fun react(conversationId: ConversationId, messageId: MessageId, emoji: String): DataResult<Unit>

    suspend fun markRead(id: ConversationId): DataResult<Unit>

    /** Opens the existing direct chat with the person or creates it. */
    suspend fun startDirect(with: UserNo): DataResult<Conversation>

    /** `Validation`: `name` required, `members` needs at least one other person. */
    suspend fun createGroup(name: String, members: List<UserNo>): DataResult<Conversation>

    suspend fun rename(id: ConversationId, name: String): DataResult<Unit>

    suspend fun setMuted(id: ConversationId, muted: Boolean): DataResult<Unit>

    /** Group chats only. */
    suspend fun addMembers(id: ConversationId, members: List<UserNo>): DataResult<Unit>

    suspend fun removeMember(id: ConversationId, member: UserNo): DataResult<Unit>

    /** The user leaves; the conversation disappears from the list. */
    suspend fun leave(id: ConversationId): DataResult<Unit>
}
```

## Calendar and meetings

```kotlin
enum class CalendarEntryType { EVENT, TASK, MEETING }

/** One line of the agenda. Tap [EventEntry] -> `EventDetail`, [TaskEntry] -> `TaskDetail`, [MeetingEntry] -> `MeetingDetail`. */
sealed interface CalendarEntry {
    val title: String
    val startAt: Instant
    val endAt: Instant?
    val allDay: Boolean
    val type: CalendarEntryType

    data class EventEntry(
        val eventId: EventId,
        override val title: String,
        override val startAt: Instant,
        override val endAt: Instant?,
        override val allDay: Boolean,
        val location: String?,
    ) : CalendarEntry {
        override val type get() = CalendarEntryType.EVENT
    }

    /** A task shown on its due date. */
    data class TaskEntry(
        val taskId: TaskId,
        override val title: String,
        override val startAt: Instant,
        override val allDay: Boolean,
        val priority: TaskPriority,
        val done: Boolean,
    ) : CalendarEntry {
        override val endAt: Instant? get() = null
        override val type get() = CalendarEntryType.TASK
    }

    data class MeetingEntry(
        val meetingId: MeetingId,
        override val title: String,
        override val startAt: Instant,
        override val endAt: Instant?,
        val location: String?,
    ) : CalendarEntry {
        override val allDay: Boolean get() = false
        override val type get() = CalendarEntryType.MEETING
    }
}

data class CalendarEvent(
    val id: EventId,
    val title: String,
    val description: String,
    val location: String?,
    val startAt: Instant,
    val endAt: Instant,
    val allDay: Boolean,
    val attendees: List<Person>,
    val organizer: Person,
)

data class EventDraft(
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val startAt: Instant? = null,
    val endAt: Instant? = null,
    val allDay: Boolean = false,
    val attendees: List<UserNo> = emptyList(),
)

/** Google sync is shown but off: "Connect on the web". */
data class GoogleSyncState(val connected: Boolean)

interface CalendarRepository {
    /** Entries starting on days [from]..[to] inclusive (in the workspace time zone), sorted by start. */
    fun entries(
        from: LocalDate,
        to: LocalDate,
        types: Set<CalendarEntryType> = CalendarEntryType.entries.toSet(),
    ): Flow<LoadState<List<CalendarEntry>>>

    fun event(id: EventId): Flow<LoadState<CalendarEvent>>

    /** `Validation`: `title`, `startAt`, `endAt` (not before start). */
    suspend fun createEvent(draft: EventDraft): DataResult<CalendarEvent>

    /** `Forbidden` for events the user did not organise. */
    suspend fun updateEvent(id: EventId, draft: EventDraft): DataResult<CalendarEvent>

    suspend fun deleteEvent(id: EventId): DataResult<Unit>

    fun googleSync(): Flow<LoadState<GoogleSyncState>>
}

enum class Attendance { GOING, NOT_GOING, MAYBE }

enum class MinutesStatus { NONE, DRAFT, IN_REVIEW, APPROVED, PUBLISHED }

data class AgendaItem(val title: String, val presenter: Person?, val minutes: Int?)

data class Participant(val person: Person, val attendance: Attendance?)

data class MeetingAction(
    val id: MeetingActionId,
    val text: String,
    val owner: Person,
    val dueAt: Instant?,
    val done: Boolean,
)

data class Minutes(
    val status: MinutesStatus,
    val body: List<BodyBlock>,
    val publishedAt: Instant?,
    /** Published minutes the user must acknowledge show a button until this is set. */
    val acknowledgedAt: Instant?,
    val requiresAcknowledgement: Boolean,
)

data class Meeting(
    val id: MeetingId,
    val title: String,
    val startAt: Instant,
    val endAt: Instant,
    val location: String?,
    val chair: Person,
    val secretary: Person,
    val agenda: List<AgendaItem>,
    val participants: List<Participant>,
    val myAttendance: Attendance?,
    val minutes: Minutes,
    val actions: List<MeetingAction>,
)

enum class MeetingTime { UPCOMING, PAST }

interface MeetingRepository {
    /** UPCOMING soonest first, PAST latest first. */
    fun meetings(time: MeetingTime): Flow<LoadState<List<Meeting>>>

    fun meeting(id: MeetingId): Flow<LoadState<Meeting>>

    /** `Forbidden` while minutes are in review or approved (the API locks attendance). */
    suspend fun setAttendance(id: MeetingId, attendance: Attendance): DataResult<Unit>

    /** Only actions owned by the user; `Forbidden` otherwise. */
    suspend fun setActionDone(meetingId: MeetingId, actionId: MeetingActionId, done: Boolean): DataResult<Unit>

    /** Only published minutes that require it. */
    suspend fun acknowledgeMinutes(id: MeetingId): DataResult<Unit>
}
```

## Profile, signature, preferences

```kotlin
data class Profile(
    val userNo: UserNo,
    val name: String,
    val otherName: String?,
    /** Read only: sign-in identity. */
    val email: String,
    val phone: String?,
    /** Read only: set by an administrator. */
    val department: String,
    val jobTitle: String,
    /** BCP 47 tag, for example `en`. */
    val language: String,
    /** IANA id, for example `Africa/Nairobi`. */
    val timeZone: String,
    val avatarSeed: Int,
    val photo: FileContent.Bytes?,
)

/** The editable fields of [Profile]. `Validation(name)` when blank. */
data class ProfileEdit(
    val name: String,
    val otherName: String?,
    val phone: String?,
    val language: String,
    val timeZone: String,
)

interface ProfileRepository {
    fun profile(): Flow<LoadState<Profile>>

    suspend fun update(edit: ProfileEdit): DataResult<Profile>

    suspend fun changePhoto(photo: FileContent.Bytes): DataResult<Unit>
}

/** Drawn signatures are strokes of points as fractions (0..1) of the pad; uploaded ones are an image. */
sealed interface SignatureArtwork {
    data class Drawn(val strokes: List<List<StrokePoint>>) : SignatureArtwork

    data class Image(val content: FileContent.Bytes) : SignatureArtwork
}

data class StrokePoint(val x: Float, val y: Float)

data class SavedSignature(val artwork: SignatureArtwork, val updatedAt: Instant)

interface SignatureRepository {
    /** Null content means nothing is saved yet. */
    fun saved(): Flow<LoadState<SavedSignature?>>

    /** E-mails a 6-digit code, needed to replace an existing signature. Demo code: 123456. */
    suspend fun requestChangeCode(): DataResult<Unit>

    /**
     * Saves as "my signature". [code] is required when one is already saved: wrong or missing gives
     * `Validation(code)`. Artwork with no strokes gives `Validation(signature)`.
     */
    suspend fun save(artwork: SignatureArtwork, code: String?): DataResult<SavedSignature>
}

enum class AppTheme { SYSTEM, LIGHT, DARK }

enum class DocumentsLayout { LIST, GRID }

data class AppPreferences(
    val theme: AppTheme = AppTheme.SYSTEM,
    val biometricLock: Boolean = false,
    val documentsLayout: DocumentsLayout = DocumentsLayout.LIST,
    val documentsSortBy: SortBy = SortBy.NAME,
    val documentsSortDirection: SortDirection = SortDirection.ASCENDING,
)

enum class NotificationCategory { APPROVALS, MEMOS, LETTERS_AND_CIRCULARS, TASKS, MENTIONS }

data class QuietHours(val enabled: Boolean, val start: LocalTime, val end: LocalTime)

/** Web sign-in alerts are always on and not part of [categories]. */
data class NotificationPreferences(
    val pushEnabled: Boolean,
    val categories: Map<NotificationCategory, Boolean>,
    val quietHours: QuietHours,
)

/**
 * The demo implementation keeps these in memory. The real one must persist them: theme and documents
 * layout are expected to survive restarts.
 */
interface PreferencesRepository {
    /** Synchronous value so the theme applies on the first frame. */
    val appPreferences: StateFlow<AppPreferences>

    suspend fun setTheme(theme: AppTheme)

    /** The UI asks for biometrics first; this stores the result. */
    suspend fun setBiometricLock(enabled: Boolean)

    suspend fun setDocumentsLayout(layout: DocumentsLayout)

    suspend fun setDocumentsSort(by: SortBy, direction: SortDirection)

    fun notificationPreferences(): Flow<LoadState<NotificationPreferences>>

    suspend fun updateNotificationPreferences(update: (NotificationPreferences) -> NotificationPreferences): DataResult<Unit>
}
```

## Web sign-in

```kotlin
/** The whole feature is simulated. ASSUMPTION(api): none of this exists in the collection. */
data class WebSignInStatus(
    val enabled: Boolean,
    val enrolledAt: Instant?,
)

data class WebSignInDevice(
    val id: DeviceId,
    val name: String,
    val platform: String,
    val lastUsedAt: Instant,
    val isThisPhone: Boolean,
)

enum class RequestStatus { PENDING, APPROVED, DENIED, REPORTED, CANCELLED, EXPIRED }

data class WebSignInRequest(
    val id: SignInRequestId,
    val browser: String,
    val os: String,
    val location: String,
    val ip: String,
    val requestedAt: Instant,
    /** Requests live 60 seconds. */
    val expiresAt: Instant,
    val status: RequestStatus,
    /** Wrong numbers allowed before the request is cancelled; starts at 3. */
    val attemptsLeft: Int,
)

/** Result of typing the number shown on the computer. */
sealed interface ApprovalOutcome {
    data object Approved : ApprovalOutcome

    /** "That number doesn't match", [attemptsLeft] tries remain (2, then 1). */
    data class WrongNumber(val attemptsLeft: Int) : ApprovalOutcome

    /** The third wrong number cancels the request. */
    data object Cancelled : ApprovalOutcome

    data object Expired : ApprovalOutcome
}

data class BackupCode(val code: String, val used: Boolean)

data class OfflineCode(val code: String, val validUntil: Instant, val periodSeconds: Int)

enum class SignInOutcome { APPROVED, DENIED, REPORTED, EXPIRED }

data class SignInHistoryEntry(
    val id: String,
    val outcome: SignInOutcome,
    val browser: String,
    val os: String,
    val location: String,
    val at: Instant,
)

interface WebSignInRepository {
    fun status(): Flow<LoadState<WebSignInStatus>>

    fun devices(): Flow<LoadState<List<WebSignInDevice>>>

    /**
     * The request waiting for the user, or null. Emits null again when it expires or is answered.
     * Never fails, so Home can ignore it when quiet.
     */
    fun pendingRequest(): Flow<WebSignInRequest?>

    /** A specific request, also after it ended (to show expired or cancelled states). */
    fun request(id: SignInRequestId): Flow<LoadState<WebSignInRequest>>

    /**
     * Enrols this phone. Demo setup code: `NWH4-7QK2` (case, spaces and dashes ignored). Anything else gives
     * `Validation(code)`. On success returns the 8 backup codes (also readable via [backupCodes]).
     */
    suspend fun enrol(setupCode: String): DataResult<List<BackupCode>>

    /** The caller has already done the biometric check. `Validation(number)` unless it is two digits. */
    suspend fun approve(id: SignInRequestId, number: String): DataResult<ApprovalOutcome>

    suspend fun deny(id: SignInRequestId): DataResult<Unit>

    /** Denies and records "reported". */
    suspend fun reportNotMe(id: SignInRequestId): DataResult<Unit>

    /** TOTP (RFC 6238, SHA-1, 6 digits, 30 s). Emits a new code every period. */
    fun offlineCode(): Flow<OfflineCode>

    fun backupCodes(): Flow<LoadState<List<BackupCode>>>

    suspend fun removeDevice(id: DeviceId): DataResult<Unit>

    /** Removing this phone turns the feature off. */
    suspend fun turnOff(): DataResult<Unit>

    fun history(): Flow<LoadState<List<SignInHistoryEntry>>>
}
```

## Teams, delegations, recycle bin, assistant

```kotlin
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
```

## Totp (`security`)

```kotlin
object Totp {
    fun generate(secret: ByteArray, epochSeconds: Long, digits: Int = 6, periodSeconds: Int = 30): String
    fun secondsRemaining(epochSeconds: Long, periodSeconds: Int = 30): Int
}
object Base32 { fun decode(text: String): ByteArray }
```

Pure Kotlin (SHA-1, HMAC); RFC 6238 vectors are in the tests.

# Fake data (core:data-fake)

`fakeDataModule` (Koin) binds every interface above plus `DemoController`, all on one in-memory store. Tests use `createFakeDataModule(clock, scope, config)` or build `FakeStore` directly. The signed-in user is **Amara Okello** (`UserNo(1)`, Operations Manager) in **Northwind Holdings** (`WorkspaceId(104)`). The second workspace is **Lakeside Foundation** (`WorkspaceId(212)`), small and mostly empty, to prove data follows the workspace.

## DemoController

```kotlin
enum class Scenario { Normal, Slow, Empty, Error, NoPermission }
interface DemoController {
    val scenario: StateFlow<Scenario>
    fun setScenario(scenario: Scenario)
    fun simulateWebSignIn()                 // new 60 s pending request + WEB_SIGN_IN notification; replaces older pending ones
    fun simulateNotification()              // adds the next of 6 canned notifications
    val currentWebSignInNumber: StateFlow<String?>   // the two digits to type; null when nothing pending
    fun clearSavedSignature()               // try the "no signature yet" paths
    fun reset()                             // reseed; keeps user, workspace, scenario
}
```

- Normal: 300-700 ms per call. Slow: 2.5-4.5 s. Empty: lists empty, counts 0, single items still open. Error: reads fail `Offline`; an action fails `Offline` once, succeeds on retry, fails again the next time. NoPermission: reads and actions fail `Forbidden`.
- Changing the scenario re-emits every open flow.

## Cross-module effects (one store)

- Workflow approve/reject/send back/delegate/sign: updates the lists, scope counts, Home needs-action, `BadgeCounts.home`, marks that workflow's notifications read, and adds history events. A workflow I acted on appears in `PASSED_THROUGH_ME`.
- Memo/letter/circular acknowledge: marks read, removes it from needs-action, updates counts, badges, Home and the notification.
- Delete (documents): item leaves folder, recent files and search, enters the recycle bin (`DeletedItemId(ref.raw)`); restore returns it (to the top level if its folder is gone). `undoDelete` is the snackbar undo.
- Accepting an invitation adds the workspace to `workspaces()`, removes the invitation; `switchWorkspace` then shows an empty workspace.
- Upload appears in the folder and at the top of `recentFiles`.
- Completing a task changes `TaskList`, `HomeCounters.tasksToday` and `todaysTasks`.

## Semantics worth knowing

- Workflow scopes: `MY_ACTION` = open and I am an active actor not yet decided (overdue first, then soonest due); `PASSED_THROUGH_ME` = I have decided on a stage; `SENT_BACK`; `COMPLETED` (approved, rejected, cancelled); `CREATED_BY_ME`; `ALL_INVOLVED` = anything I own, act on or acted on. An open workflow past its `dueAt` reads as `OVERDUE`.
- ESIGN: approving the stage needs every document signed first (`Validation("documents")`); signing the last document that needs me approves my stage automatically. `signDocument` needs a saved signature or a `oneTimeSignature` (`Validation("signature")`) and a valid placement (`Validation("placement")`).
- Conflict: `wf-conflict` fails the first `act` with `Failure(Conflict)` because another approver (Tomas Brandt) already approved; reload shows the next stage and the user no longer awaiting action. A second `act` on that stage is also `Conflict`; on the new stage `Forbidden`.
- `act` on a stage that is not the current one: `Conflict`; when it is not the user's turn: `Forbidden`.
- `SendBack` is unavailable on stage 1 (`canSendBack()`); `toStage` must be earlier.
- Folder names: `ItemNames.validate` (1-120 chars after trim, none of `/\:*?"<>|`, no case-insensitive duplicate). Repositories return `Validation("name")`.
- Memo paging: pass a growing `limit`; `MemoPage.hasMore`. Memos are newest first.
- Tasks: overdue = open and past `dueAt` (all-day tasks only after their day ends). `TaskSummary.dueToday` excludes overdue. Home `needsAction` is overdue first, then soonest due.
- Uploads: names containing "fail" (any case) end in `UploadState.Failed` at 75 percent progress; a taken name becomes `Name (1).ext`. Destination needs edit permission.
- Web sign-in: 3 tries (2 left, 1 left, then `Cancelled`); request expires after 60 s (`pendingRequest` emits null, `approve` returns `Expired`). The offline code is real TOTP (SHA-1, 6 digits, 30 s) of a fixed demo secret.
- Preferences are in memory only in the fake; the real one must persist theme and documents layout.
- `FilePreview.Pdf` carries real PDF bytes (`FileContent.Bytes`) for `core:platform`'s renderer.
- Seed ids are readable strings, not UUIDs.

## Test inputs

- Sign-in: any e-mail/password works except password `wrong` (Unauthorized). Invalid e-mail or empty password gives field errors.
- Web sign-in setup code: `NWH4-7QK2` (case, spaces, dashes ignored).
- Signature change code: `123456`.
- Organizations to join: 507 has a pending request (`Conflict`); 611 and 700 can be requested again; 330 (`inv-harbor`) and 418 (`inv-pinewood`) are invitations; `jr-greenfield` is pending, `jr-summit` rejected, `jr-oakridge` cancelled.

## Seed ids

| Area | Ids |
|---|---|
| Workflows (Northwind) | `wf-payrun` (due in 5 min, my action), `wf-bluewater` (21 days overdue, stage 3, 6 attachments, send back possible), `wf-esign-one` (1 document), `wf-esign-two` (2 documents), `wf-conflict`, `wf-travel`, `wf-leave` (sent back), `wf-lease`, `wf-newhire`, `wf-licence`, `wf-draft`, `wf-audit`, `wf-marketing`, `wf-long` (very long title, no attachments); Lakeside `wf-lk-grant` |
| Memos | `memo-year-end` (acknowledge), `memo-cutoff` (acknowledge, overdue), `memo-policy`, `memo-q1-plan` (feedback, 6 attachments), `memo-closure` (read only, no attachments), `memo-warehouse-case` (feedback done), `memo-site-visit` (sent, 8 of 9+ read), `memo-network`; drafts `draft-holiday-rota`, `draft-early`; Lakeside `lk-memo-1`, `lk-memo-2` |
| Letters | `letter-rent-review` (acknowledge, expires in 20 days), `letter-insurance`, `letter-audit`, `letter-renewal`, `letter-tax` ... (6 in tray, 3 out tray) |
| Circulars | `circ-holiday`, `circ-security` (acknowledge), `circ-parking`, `circ-ethics`, `circ-wellbeing`, `circ-finance`, `circ-welcome` |
| Tasks | `task-board-pack` (due in 5 min), `task-certificates` (21 days overdue); 18+ Northwind tasks, 3 Lakeside |
| Folders | `fld-finance`, `fld-finance-budgets`, `fld-finance-fy2026`, `fld-finance-reports`, `fld-finance-tax`, `fld-legal` (read only), `fld-legal-suppliers`, `fld-legal-hold`, `fld-it`, `fld-ops-facilities`, `fld-proc-vendors`, `fld-old-templates` (in bin) |
| Files | `file-travel-policy` (6-page PDF), `file-renewal-letter` (1-page PDF), `file-warehouse-photo`, `file-ticket-chart` (PNG), `file-walkround-notes` (text), `file-long-name` (150+ character name), `file-supplier-code` |
| Conversations | `conv-daniel`, `conv-zainab`, `conv-joseph`, `conv-tomas`, `conv-elena`, `conv-warehouse`, `conv-ops`, `conv-proc-ops` (one has a FAILED message, a deleted message, reactions) |
| Meetings | `mtg-steering`, `mtg-vendor`, `mtg-safety`, `mtg-ops-weekly`, `mtg-tender`, `mtg-budget` |
| Recycle bin | 9 items; two under legal hold (`LH-2026-004`, cannot be deleted permanently), one retention, one folder (`fld-old-templates`) |
| Web sign-in | devices `dev-phone`, `dev-tablet`; 6 history entries; 8 backup codes |
| Delegations | 1 upcoming, 2 past, none active |
