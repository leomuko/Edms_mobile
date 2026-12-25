package com.edmsplus.mobile.feature.workflows

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.VersionId
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.documents.FilePreview
import com.edmsplus.mobile.core.domain.people.Department
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.people.Role
import com.edmsplus.mobile.core.domain.profile.SavedSignature
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.profile.SignatureRepository
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.session.WorkspaceRole
import com.edmsplus.mobile.core.domain.workflows.ActorDecision
import com.edmsplus.mobile.core.domain.workflows.CompletionRule
import com.edmsplus.mobile.core.domain.workflows.SignatureOptions
import com.edmsplus.mobile.core.domain.workflows.SignaturePlacement
import com.edmsplus.mobile.core.domain.workflows.StageActor
import com.edmsplus.mobile.core.domain.workflows.StageDecision
import com.edmsplus.mobile.core.domain.workflows.StageState
import com.edmsplus.mobile.core.domain.workflows.Workflow
import com.edmsplus.mobile.core.domain.workflows.WorkflowAttachment
import com.edmsplus.mobile.core.domain.workflows.WorkflowFilter
import com.edmsplus.mobile.core.domain.workflows.WorkflowList
import com.edmsplus.mobile.core.domain.workflows.WorkflowPriority
import com.edmsplus.mobile.core.domain.workflows.WorkflowRepository
import com.edmsplus.mobile.core.domain.workflows.WorkflowScope
import com.edmsplus.mobile.core.domain.workflows.WorkflowStage
import com.edmsplus.mobile.core.domain.workflows.WorkflowStatus
import com.edmsplus.mobile.core.domain.workflows.WorkflowType
import com.edmsplus.mobile.core.domain.workflows.WorkflowViewer
import com.edmsplus.mobile.core.platform.BiometricAuthenticator
import com.edmsplus.mobile.core.platform.BiometricAvailability
import com.edmsplus.mobile.core.platform.BiometricResult
import com.edmsplus.mobile.core.platform.PdfDocument
import com.edmsplus.mobile.core.platform.PdfOpenResult
import com.edmsplus.mobile.core.platform.PdfPageResult
import com.edmsplus.mobile.core.platform.PdfPageSize
import com.edmsplus.mobile.core.platform.PdfRenderer
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

val ME = person(1, "Amara Okello")
val OWNER = person(2, "Tomas Brandt")
val COLLEAGUE = person(3, "Zainab Idowu")

fun person(no: Long, name: String) = Person(UserNo(no), name, "p$no@example.com", "Analyst", "Finance", DepartmentId(1), no.toInt())

val T0 = Instant.fromEpochSeconds(1_800_000_000)

fun stage(no: Int, state: StageState, actors: List<StageActor> = emptyList()) =
    WorkflowStage(no, "Stage $no", 48, CompletionRule.ANY, state, actors, T0)

fun actor(person: Person, decision: ActorDecision = ActorDecision.PENDING) = StageActor(person, decision, null, null)

fun document(id: String, needsSignature: Boolean = false, signed: Boolean = false) =
    WorkflowAttachment(Attachment(FileId(id), "$id.pdf", FileKind.PDF, 1000), needsSignature, signed)

/** A workflow on [currentStage] of [stages] stages, awaiting the user's action unless [awaiting] is false. */
fun workflow(
    id: String = "wf-1",
    type: WorkflowType = WorkflowType.APPROVAL,
    status: WorkflowStatus = WorkflowStatus.IN_PROGRESS,
    stages: Int = 3,
    currentStage: Int = 2,
    awaiting: Boolean = true,
    attachments: List<WorkflowAttachment> = emptyList(),
    department: String = "Finance",
) = Workflow(
    id = WorkflowId(id),
    reference = "WF-$id",
    title = "Workflow $id",
    type = type,
    status = status,
    priority = WorkflowPriority.MEDIUM,
    department = department,
    owner = OWNER,
    createdAt = T0,
    dueAt = null,
    description = "",
    stages = (1..stages).map { no ->
        stage(no, if (no < currentStage) StageState.COMPLETED else if (no == currentStage) StageState.ACTIVE else StageState.UPCOMING, listOf(actor(ME)))
    },
    attachments = attachments,
    events = emptyList(),
    viewer = WorkflowViewer(awaitingAction = awaiting, isOwner = false, hasActed = false),
)

class FakeWorkflows(initial: Workflow = workflow()) : WorkflowRepository {
    val current = MutableStateFlow<LoadState<Workflow>>(LoadState.Content(initial))
    val items = MutableStateFlow(listOf(initial))

    data class ListRequest(val scope: WorkflowScope, val query: String, val filter: WorkflowFilter)

    val listRequests = mutableListOf<ListRequest>()
    var listOverride: Flow<LoadState<WorkflowList>>? = null

    val actCalls = mutableListOf<Pair<Int, StageDecision>>()
    val actResults = ArrayDeque<DataResult<Workflow>>()
    /** When set, [act] waits for it, so a test can tap again while the first request is still running. */
    var actGate: CompletableDeferred<Unit>? = null

    val signCalls = mutableListOf<Pair<FileId, SignaturePlacement>>()
    val signOptions = mutableListOf<SignatureOptions>()
    val signOneTime = mutableListOf<SignatureArtwork?>()
    val signResults = ArrayDeque<DataResult<Workflow>>()
    var signGate: CompletableDeferred<Unit>? = null

    override fun workflows(scope: WorkflowScope, query: String, filter: WorkflowFilter): Flow<LoadState<WorkflowList>> {
        listRequests += ListRequest(scope, query, filter)
        return listOverride ?: items.map { all ->
            LoadState.Content(WorkflowList(all.filter { query.isBlank() || it.title.contains(query, true) }, WorkflowScope.entries.associateWith { all.size }))
        }
    }

    override fun workflow(id: WorkflowId): Flow<LoadState<Workflow>> = current

    override suspend fun act(id: WorkflowId, stageNo: Int, decision: StageDecision): DataResult<Workflow> {
        actCalls += stageNo to decision
        actGate?.await()
        return actResults.removeFirstOrNull() ?: DataResult.Success((current.value as LoadState.Content).value)
    }

    override suspend fun signDocument(id: WorkflowId, fileId: FileId, placement: SignaturePlacement, options: SignatureOptions, oneTimeSignature: SignatureArtwork?): DataResult<Workflow> {
        signOneTime += oneTimeSignature
        signCalls += fileId to placement
        signOptions += options
        signGate?.await()
        return signResults.removeFirstOrNull() ?: DataResult.Success((current.value as LoadState.Content).value)
    }
}

class FakeDirectory(private val people: List<Person> = listOf(ME, OWNER, COLLEAGUE)) : DirectoryRepository {
    override fun people(query: String, departmentId: DepartmentId?): Flow<LoadState<List<Person>>> =
        MutableStateFlow(LoadState.Content(people))

    override fun departments(): Flow<LoadState<List<Department>>> = MutableStateFlow(LoadState.Content(emptyList()))
    override fun roles(): Flow<LoadState<List<Role>>> = MutableStateFlow(LoadState.Content(emptyList()))
    override suspend fun person(userNo: UserNo): DataResult<Person> = DataResult.Failure(DataError.NotFound)
}

class FakeSession(user: Person = ME) : SessionRepository {
    private val state = MutableStateFlow<Session>(Session.Active(user, Workspace(WorkspaceId(1), "Northwind", WorkspaceRole.NORMAL, 10)))
    override val session: StateFlow<Session> = state.asStateFlow()
    override suspend fun signIn(email: String, password: String, keepSignedIn: Boolean) = unused()
    override suspend fun signInWithGoogle(keepSignedIn: Boolean) = unused()
    override suspend fun signInWithMicrosoft(keepSignedIn: Boolean) = unused()
    override suspend fun register(fullName: String, email: String, password: String) = unused()
    override suspend fun resendVerification(email: String) = unused()
    override suspend fun requestPasswordReset(email: String) = unused()
    override suspend fun selectWorkspace(id: WorkspaceId) = unused()
    override suspend fun switchWorkspace(id: WorkspaceId) = unused()
    override suspend fun signOut() = Unit
    private fun unused(): DataResult<Unit> = error("not used by workflows")
}

class FakeSignatures(saved: SavedSignature? = SavedSignature(SignatureArtwork.Image(FileContent.Bytes(byteArrayOf(1), "image/png")), T0)) : SignatureRepository {
    val savedFlow = MutableStateFlow<LoadState<SavedSignature?>>(LoadState.Content(saved))
    val saveCalls = mutableListOf<Pair<SignatureArtwork, String?>>()
    var saveResult: DataResult<SavedSignature>? = null
    var saveGate: CompletableDeferred<Unit>? = null
    var codeRequests = 0

    override fun saved(): Flow<LoadState<SavedSignature?>> = savedFlow
    override suspend fun requestChangeCode(): DataResult<Unit> {
        codeRequests++
        return DataResult.Success(Unit)
    }

    override suspend fun save(artwork: SignatureArtwork, code: String?): DataResult<SavedSignature> {
        saveCalls += artwork to code
        saveGate?.await()
        return saveResult ?: DataResult.Success(SavedSignature(artwork, T0))
    }
}

class FakePdf(pages: Int = 3, aspect: Float = 1.4f) : PdfDocument {
    override val pageSizes = List(pages) { PdfPageSize(100f, 100f * aspect) }
    override val pageCount = pages
    var closed = false
    override suspend fun renderPage(pageIndex: Int, widthPx: Int): PdfPageResult = PdfPageResult.Failed
    override fun close() {
        closed = true
    }
}

class FakeRenderer : PdfRenderer {
    val opened = mutableListOf<FakePdf>()
    override suspend fun open(bytes: ByteArray): PdfOpenResult = PdfOpenResult.Opened(FakePdf().also { opened += it })
}

class FakeDocuments : DocumentsRepository by NotUsedDocuments() {
    override suspend fun previewOf(fileId: FileId, versionId: VersionId?): DataResult<FilePreview> =
        DataResult.Success(FilePreview.Pdf(FileContent.Bytes(byteArrayOf(1, 2, 3), "application/pdf")))
}

private class NotUsedDocuments : DocumentsRepository {
    override fun folder(id: com.edmsplus.mobile.core.domain.FolderId, sortBy: com.edmsplus.mobile.core.domain.documents.SortBy, direction: com.edmsplus.mobile.core.domain.documents.SortDirection, filter: com.edmsplus.mobile.core.domain.documents.ItemFilter) = error("not used")
    override fun recentFiles(limit: Int) = error("not used")
    override fun file(id: FileId) = error("not used")
    override fun versions(id: FileId) = error("not used")
    override fun activity(id: FileId) = error("not used")
    override fun upload(item: com.edmsplus.mobile.core.domain.documents.UploadItem, destination: com.edmsplus.mobile.core.domain.FolderId) = error("not used")
    override suspend fun createFolder(parent: com.edmsplus.mobile.core.domain.FolderId, name: String) = error("not used")
    override suspend fun rename(item: com.edmsplus.mobile.core.domain.documents.ItemRef, newName: String) = error("not used")
    override suspend fun move(items: List<com.edmsplus.mobile.core.domain.documents.ItemRef>, destination: com.edmsplus.mobile.core.domain.FolderId) = error("not used")
    override suspend fun copy(items: List<com.edmsplus.mobile.core.domain.documents.ItemRef>, destination: com.edmsplus.mobile.core.domain.FolderId) = error("not used")
    override suspend fun delete(items: List<com.edmsplus.mobile.core.domain.documents.ItemRef>) = error("not used")
    override suspend fun undoDelete(items: List<com.edmsplus.mobile.core.domain.documents.ItemRef>) = error("not used")
    override suspend fun checkDestination(items: List<com.edmsplus.mobile.core.domain.documents.ItemRef>, destination: com.edmsplus.mobile.core.domain.FolderId) = error("not used")
    override suspend fun previewOf(fileId: FileId, versionId: VersionId?) = error("not used")
    override suspend fun content(fileId: FileId, versionId: VersionId?) = error("not used")
    override suspend fun shareInfo(fileId: FileId) = error("not used")
}

class FakeBiometrics(
    var availability: BiometricAvailability = BiometricAvailability.NoHardware,
    var result: BiometricResult = BiometricResult.Success,
) : BiometricAuthenticator {
    var prompts = 0
    override fun availability(): BiometricAvailability = availability
    override suspend fun authenticate(title: String, subtitle: String?): BiometricResult {
        prompts++
        return result
    }
}
