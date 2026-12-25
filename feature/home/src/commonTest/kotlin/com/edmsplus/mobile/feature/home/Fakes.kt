package com.edmsplus.mobile.feature.home

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.Comment
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.DeviceId
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.NotificationId
import com.edmsplus.mobile.core.domain.SignInRequestId
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.VersionId
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.documents.DestinationCheck
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.FileActivity
import com.edmsplus.mobile.core.domain.documents.FileDetail
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.FilePreview
import com.edmsplus.mobile.core.domain.documents.FileVersion
import com.edmsplus.mobile.core.domain.documents.Folder
import com.edmsplus.mobile.core.domain.documents.FolderContent
import com.edmsplus.mobile.core.domain.documents.ItemFilter
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.domain.documents.ShareInfo
import com.edmsplus.mobile.core.domain.documents.SortBy
import com.edmsplus.mobile.core.domain.documents.SortDirection
import com.edmsplus.mobile.core.domain.documents.UploadItem
import com.edmsplus.mobile.core.domain.documents.UploadState
import com.edmsplus.mobile.core.domain.home.ActionBucket
import com.edmsplus.mobile.core.domain.home.ActionRequired
import com.edmsplus.mobile.core.domain.home.HomeCounters
import com.edmsplus.mobile.core.domain.home.HomeRepository
import com.edmsplus.mobile.core.domain.home.NeedsActionItem
import com.edmsplus.mobile.core.domain.home.NeedsActionKind
import com.edmsplus.mobile.core.domain.home.NeedsActionList
import com.edmsplus.mobile.core.domain.notifications.Notification
import com.edmsplus.mobile.core.domain.notifications.NotificationKind
import com.edmsplus.mobile.core.domain.notifications.NotificationRepository
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.session.WorkspaceRole
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.domain.tasks.TaskAssignment
import com.edmsplus.mobile.core.domain.tasks.TaskDraft
import com.edmsplus.mobile.core.domain.tasks.TaskList
import com.edmsplus.mobile.core.domain.tasks.TaskPriority
import com.edmsplus.mobile.core.domain.tasks.TaskRepository
import com.edmsplus.mobile.core.domain.tasks.TaskStatus
import com.edmsplus.mobile.core.domain.tasks.TaskView
import com.edmsplus.mobile.core.domain.websignin.ApprovalOutcome
import com.edmsplus.mobile.core.domain.websignin.BackupCode
import com.edmsplus.mobile.core.domain.websignin.OfflineCode
import com.edmsplus.mobile.core.domain.websignin.RequestStatus
import com.edmsplus.mobile.core.domain.websignin.SignInHistoryEntry
import com.edmsplus.mobile.core.domain.websignin.WebSignInDevice
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import com.edmsplus.mobile.core.domain.websignin.WebSignInRequest
import com.edmsplus.mobile.core.domain.websignin.WebSignInStatus
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

private fun unused(): Nothing = error("not used by these tests")

internal val Amara = Person(
    userNo = UserNo(1),
    name = "Amara Okello",
    email = "amara.okello@example.com",
    jobTitle = "Operations Manager",
    department = "Operations",
    departmentId = DepartmentId(1),
    avatarSeed = 3,
)

internal class FakeSessionRepository : SessionRepository {
    override val session = MutableStateFlow<Session>(
        Session.Active(Amara, Workspace(WorkspaceId(104), "Northwind Holdings", WorkspaceRole.ADMIN, memberCount = 40)),
    )

    override suspend fun signIn(email: String, password: String, keepSignedIn: Boolean): DataResult<Unit> = unused()
    override suspend fun signInWithGoogle(keepSignedIn: Boolean): DataResult<Unit> = unused()
    override suspend fun signInWithMicrosoft(keepSignedIn: Boolean): DataResult<Unit> = unused()
    override suspend fun register(fullName: String, email: String, password: String): DataResult<Unit> = unused()
    override suspend fun resendVerification(email: String): DataResult<Unit> = unused()
    override suspend fun requestPasswordReset(email: String): DataResult<Unit> = unused()
    override suspend fun selectWorkspace(id: WorkspaceId): DataResult<Unit> = unused()
    override suspend fun switchWorkspace(id: WorkspaceId): DataResult<Unit> = unused()
    override suspend fun signOut() = unused()
}

internal class FakeHomeRepository : HomeRepository {
    val needsActionFlow = MutableStateFlow<LoadState<NeedsActionList>>(LoadState.Content(needsActionList()))
    val countersFlow = MutableStateFlow<LoadState<HomeCounters>>(LoadState.Content(HomeCounters(2, 3, 4, 1)))
    val tasksFlow = MutableStateFlow<LoadState<List<Task>>>(LoadState.Content(emptyList()))

    /** Replace to answer per type filter. */
    var needsActionSource: (NeedsActionKind?) -> Flow<LoadState<NeedsActionList>> = { needsActionFlow }
    val requestedKinds = mutableListOf<NeedsActionKind?>()
    var needsActionSubscriptions = 0
    var countersSubscriptions = 0

    override fun needsAction(kind: NeedsActionKind?, limit: Int?): Flow<LoadState<NeedsActionList>> {
        requestedKinds += kind
        needsActionSubscriptions++
        return needsActionSource(kind)
    }

    override fun counters(): Flow<LoadState<HomeCounters>> {
        countersSubscriptions++
        return countersFlow
    }
    override fun todaysTasks(limit: Int): Flow<LoadState<List<Task>>> = tasksFlow
}

internal class FakeTaskRepository : TaskRepository {
    val completed = mutableListOf<TaskId>()
    val reopened = mutableListOf<TaskId>()
    var completeResult: DataResult<Unit> = DataResult.Success(Unit)
    var gate: kotlinx.coroutines.CompletableDeferred<Unit>? = null

    override suspend fun complete(id: TaskId): DataResult<Unit> {
        completed += id
        gate?.await()
        return completeResult
    }

    override suspend fun reopen(id: TaskId): DataResult<Unit> {
        reopened += id
        return DataResult.Success(Unit)
    }

    override fun tasks(view: TaskView, assignment: TaskAssignment, query: String): Flow<LoadState<TaskList>> = unused()
    override fun task(id: TaskId): Flow<LoadState<Task>> = unused()
    override suspend fun create(draft: TaskDraft): DataResult<Task> = unused()
    override suspend fun update(id: TaskId, draft: TaskDraft): DataResult<Task> = unused()
    override suspend fun delete(id: TaskId): DataResult<Unit> = unused()
    override suspend fun comment(id: TaskId, text: String): DataResult<Comment> = unused()
}

internal class FakeDocumentsRepository : DocumentsRepository {
    val recent = MutableStateFlow<LoadState<List<FileItem>>>(LoadState.Content(emptyList()))

    override fun recentFiles(limit: Int): Flow<LoadState<List<FileItem>>> = recent

    override fun folder(id: FolderId, sortBy: SortBy, direction: SortDirection, filter: ItemFilter): Flow<LoadState<FolderContent>> = unused()
    override fun file(id: FileId): Flow<LoadState<FileDetail>> = unused()
    override fun versions(id: FileId): Flow<LoadState<List<FileVersion>>> = unused()
    override fun activity(id: FileId): Flow<LoadState<List<FileActivity>>> = unused()
    override fun upload(item: UploadItem, destination: FolderId): Flow<UploadState> = unused()
    override suspend fun createFolder(parent: FolderId, name: String): DataResult<Folder> = unused()
    override suspend fun rename(item: ItemRef, newName: String): DataResult<Unit> = unused()
    override suspend fun move(items: List<ItemRef>, destination: FolderId): DataResult<Unit> = unused()
    override suspend fun copy(items: List<ItemRef>, destination: FolderId): DataResult<Unit> = unused()
    override suspend fun delete(items: List<ItemRef>): DataResult<Unit> = unused()
    override suspend fun undoDelete(items: List<ItemRef>): DataResult<Unit> = unused()
    override suspend fun checkDestination(items: List<ItemRef>, destination: FolderId): DestinationCheck = unused()
    override suspend fun previewOf(fileId: FileId, versionId: VersionId?): DataResult<FilePreview> = unused()
    override suspend fun content(fileId: FileId, versionId: VersionId?): DataResult<FileContent.Bytes> = unused()
    override suspend fun shareInfo(fileId: FileId): DataResult<ShareInfo> = unused()
}

internal class FakeNotificationRepository : NotificationRepository {
    val list = MutableStateFlow<LoadState<List<Notification>>>(LoadState.Content(emptyList()))
    val markedRead = mutableListOf<NotificationId>()
    val markedUnread = mutableListOf<NotificationId>()
    var markAllCalls = 0
    var markResult: DataResult<Unit> = DataResult.Success(Unit)

    override fun notifications(): Flow<LoadState<List<Notification>>> = list
    override fun unreadCount(): Flow<Int> = kotlinx.coroutines.flow.MutableStateFlow(0)

    override suspend fun markRead(id: NotificationId): DataResult<Unit> {
        markedRead += id
        return markResult
    }

    override suspend fun markUnread(id: NotificationId): DataResult<Unit> {
        markedUnread += id
        return markResult
    }

    override suspend fun markAllRead(): DataResult<Unit> {
        markAllCalls++
        return markResult
    }
}

internal class FakeWebSignInRepository : WebSignInRepository {
    val pending = MutableStateFlow<WebSignInRequest?>(null)

    override fun pendingRequest(): Flow<WebSignInRequest?> = pending

    override fun status(): Flow<LoadState<WebSignInStatus>> = unused()
    override fun devices(): Flow<LoadState<List<WebSignInDevice>>> = unused()
    override fun request(id: SignInRequestId): Flow<LoadState<WebSignInRequest>> = unused()
    override suspend fun enrol(setupCode: String): DataResult<List<BackupCode>> = unused()
    override suspend fun approve(id: SignInRequestId, number: String): DataResult<ApprovalOutcome> = unused()
    override suspend fun deny(id: SignInRequestId): DataResult<Unit> = unused()
    override suspend fun reportNotMe(id: SignInRequestId): DataResult<Unit> = unused()
    override fun offlineCode(): Flow<OfflineCode> = unused()
    override fun backupCodes(): Flow<LoadState<List<BackupCode>>> = unused()
    override suspend fun removeDevice(id: DeviceId): DataResult<Unit> = unused()
    override suspend fun turnOff(): DataResult<Unit> = unused()
    override fun history(): Flow<LoadState<List<SignInHistoryEntry>>> = unused()
}

internal fun needsActionItem(
    key: String,
    bucket: ActionBucket = ActionBucket.TODAY,
    kind: NeedsActionKind = NeedsActionKind.WORKFLOW,
) = NeedsActionItem(
    key = key,
    kind = kind,
    title = "Item $key",
    fromName = "Daniel Mensah",
    department = "Finance",
    dueAt = null,
    required = ActionRequired.APPROVE,
    bucket = bucket,
    target = ItemTarget.Workflow(WorkflowId(key)),
)

internal fun needsActionList(vararg items: NeedsActionItem) = NeedsActionList(
    items = items.toList(),
    total = items.size,
    countsByKind = items.groupingBy { it.kind }.eachCount(),
)

internal fun task(id: String, title: String = "Task $id", dueAt: Instant? = null, allDay: Boolean = false) = Task(
    id = TaskId(id),
    title = title,
    description = "",
    startAt = null,
    dueAt = dueAt,
    allDay = allDay,
    priority = TaskPriority.P3,
    status = TaskStatus.TODO,
    assignees = listOf(Amara),
    creator = Amara,
    createdAt = Instant.fromEpochSeconds(0),
    completedAt = null,
    linkedItem = null,
    comments = emptyList(),
)

internal fun notification(
    id: String,
    at: Instant,
    read: Boolean = false,
    target: ItemTarget? = ItemTarget.Memo(MemoId("memo-$id")),
) = Notification(
    id = NotificationId(id),
    kind = NotificationKind.MEMO,
    title = "Title $id",
    body = "Body $id",
    at = at,
    read = read,
    target = target,
)

internal fun webSignInRequest() = WebSignInRequest(
    id = SignInRequestId("req-1"),
    browser = "Chrome",
    os = "Windows",
    location = "Nairobi",
    ip = "203.0.113.7",
    requestedAt = Instant.fromEpochSeconds(0),
    expiresAt = Instant.fromEpochSeconds(60),
    status = RequestStatus.PENDING,
    attemptsLeft = 3,
)
