package com.edmsplus.mobile.feature.inbox.testing

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.CircularId
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.DraftId
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.LetterId
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.VersionId
import com.edmsplus.mobile.core.domain.communications.Circular
import com.edmsplus.mobile.core.domain.communications.CircularCounts
import com.edmsplus.mobile.core.domain.communications.CircularFilter
import com.edmsplus.mobile.core.domain.communications.CircularRepository
import com.edmsplus.mobile.core.domain.communications.Letter
import com.edmsplus.mobile.core.domain.communications.LetterCounts
import com.edmsplus.mobile.core.domain.communications.LetterDirection
import com.edmsplus.mobile.core.domain.communications.LetterFilter
import com.edmsplus.mobile.core.domain.communications.LetterRepository
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.communications.MemoCounts
import com.edmsplus.mobile.core.domain.communications.MemoDraft
import com.edmsplus.mobile.core.domain.communications.MemoFilter
import com.edmsplus.mobile.core.domain.communications.MemoPage
import com.edmsplus.mobile.core.domain.communications.MemoRepository
import com.edmsplus.mobile.core.domain.communications.MemoResponse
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
import com.edmsplus.mobile.core.domain.documents.SearchKind
import com.edmsplus.mobile.core.domain.documents.SearchRepository
import com.edmsplus.mobile.core.domain.documents.SearchResults
import com.edmsplus.mobile.core.domain.documents.SearchScope
import com.edmsplus.mobile.core.domain.documents.ShareInfo
import com.edmsplus.mobile.core.domain.documents.SortBy
import com.edmsplus.mobile.core.domain.documents.SortDirection
import com.edmsplus.mobile.core.domain.documents.UploadItem
import com.edmsplus.mobile.core.domain.documents.UploadState
import com.edmsplus.mobile.core.domain.home.BadgeCounts
import com.edmsplus.mobile.core.domain.home.BadgeRepository
import com.edmsplus.mobile.core.domain.people.Department
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.people.Role
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class FakeMemoRepository(memos: List<Memo> = emptyList()) : MemoRepository {
    val all = MutableStateFlow(memos)
    val draftStore = MutableStateFlow<Map<DraftId, MemoDraft>>(emptyMap())

    /** Every `limit` asked for, in order, so tests can see paging. */
    val requestedLimits = mutableListOf<Int>()
    val requestedFilters = mutableListOf<MemoFilter>()
    val requestedQueries = mutableListOf<String>()
    val calls = mutableListOf<String>()
    val savedDrafts = mutableListOf<MemoDraft>()
    val sentDrafts = mutableListOf<MemoDraft>()

    var failNext: DataError? = null
    var sendResult: (MemoDraft) -> DataResult<Memo> = { DataResult.Success(memo("sent")) }
    var resolve: (MemoDraft) -> DataResult<List<Person>> = { draft ->
        DataResult.Success(Everyone.filter { it.userNo in draft.toPeople || it.userNo in draft.cc || it.departmentId in draft.toDepartments })
    }
    var memoLoadState: LoadState<Memo>? = null

    /** When set, acknowledge and send wait for it, so a test can tap twice while the first call is running. */
    var gate: CompletableDeferred<Unit>? = null

    private fun <T> result(value: T): DataResult<T> = failNext?.let { error ->
        failNext = null
        DataResult.Failure(error)
    } ?: DataResult.Success(value)

    private fun update(id: MemoId, change: (Memo) -> Memo) = all.value.let { list -> all.value = list.map { if (it.id == id) change(it) else it } }

    override fun memos(filter: MemoFilter, query: String, limit: Int): Flow<LoadState<MemoPage>> {
        requestedFilters += filter
        requestedQueries += query
        requestedLimits += limit
        return all.map { list ->
            val matching = list.filter { memo ->
                val inFilter = when (filter) {
                    MemoFilter.INBOX -> !memo.sentByMe
                    MemoFilter.UNREAD -> memo.isUnread
                    MemoFilter.NEEDS_ACTION -> memo.needsAction
                    MemoFilter.SENT -> memo.sentByMe
                }
                inFilter && memo.subject.contains(query, ignoreCase = true)
            }
            LoadState.Content(MemoPage(matching.take(limit), matching.size, matching.size > limit))
        }
    }

    /** Set to make [counts] fail. */
    val countsState = MutableStateFlow<LoadState<MemoCounts>?>(null)

    override fun counts(): Flow<LoadState<MemoCounts>> = combine(all, countsState) { list, override ->
        override ?: LoadState.Content(MemoCounts(list.count { it.isUnread }, list.count { it.needsAction }, draftStore.value.size))
    }

    override fun memo(id: MemoId): Flow<LoadState<Memo>> = all.map { list ->
        memoLoadState ?: list.firstOrNull { it.id == id }?.let { LoadState.Content(it) } ?: LoadState.Failed(DataError.NotFound)
    }

    override fun drafts(): Flow<LoadState<List<MemoDraft>>> = draftStore.map { LoadState.Content(it.values.toList()) }

    override suspend fun markRead(id: MemoId): DataResult<Unit> {
        calls += "markRead:${id.value}"
        update(id) { it.copy(readAt = Now) }
        return DataResult.Success(Unit)
    }

    override suspend fun markUnread(id: MemoId): DataResult<Unit> {
        calls += "markUnread:${id.value}"
        return result(Unit).also { if (it is DataResult.Success) update(id) { memo -> memo.copy(readAt = null) } }
    }

    override suspend fun acknowledge(id: MemoId): DataResult<Unit> {
        calls += "acknowledge:${id.value}"
        gate?.await()
        return result(Unit).also { if (it is DataResult.Success) update(id) { memo -> memo.copy(acknowledgedAt = Now) } }
    }

    override suspend fun respond(id: MemoId, text: String): DataResult<Unit> {
        calls += "respond:${id.value}:$text"
        return result(Unit).also { if (it is DataResult.Success) update(id) { memo -> memo.copy(response = MemoResponse(text, Now)) } }
    }

    override suspend fun comment(id: MemoId, text: String): DataResult<com.edmsplus.mobile.core.domain.Comment> {
        calls += "comment:${id.value}:$text"
        return result(com.edmsplus.mobile.core.domain.Comment(com.edmsplus.mobile.core.domain.CommentId("c"), Me, text, Now))
    }

    override suspend fun saveDraft(draft: MemoDraft): DataResult<MemoDraft> {
        savedDrafts += draft
        return result(draft.copy(updatedAt = Now)).also { if (it is DataResult.Success) draftStore.value = draftStore.value + (draft.id to it.value) }
    }

    /** Makes the next `draft` call fail with this error. */
    var draftFailure: DataError? = null

    override suspend fun draft(id: DraftId): DataResult<MemoDraft> =
        draftFailure?.let { DataResult.Failure(it) }
            ?: draftStore.value[id]?.let { DataResult.Success(it) } ?: DataResult.Failure(DataError.NotFound)

    override suspend fun discardDraft(id: DraftId): DataResult<Unit> {
        calls += "discardDraft:${id.value}"
        draftStore.value = draftStore.value - id
        return DataResult.Success(Unit)
    }

    override suspend fun resolveRecipients(draft: MemoDraft): DataResult<List<Person>> = resolve(draft)

    override suspend fun send(draft: MemoDraft): DataResult<Memo> {
        sentDrafts += draft
        gate?.await()
        return sendResult(draft)
    }
}

class FakeLetterRepository(letters: List<Letter> = emptyList()) : LetterRepository {
    val all = MutableStateFlow(letters)
    val calls = mutableListOf<String>()
    var failNext: DataError? = null

    private fun result(): DataResult<Unit> = failNext?.let { failNext = null; DataResult.Failure(it) } ?: DataResult.Success(Unit)

    private fun update(id: LetterId, change: (Letter) -> Letter) {
        all.value = all.value.map { if (it.id == id) change(it) else it }
    }

    override fun letters(filter: LetterFilter, query: String): Flow<LoadState<List<Letter>>> = all.map { list ->
        LoadState.Content(
            list.filter { letter ->
                when (filter) {
                    LetterFilter.IN_TRAY -> letter.direction == LetterDirection.IN_TRAY
                    LetterFilter.UNREAD -> letter.isUnread
                    LetterFilter.OUT_TRAY -> letter.direction == LetterDirection.OUT_TRAY
                } && letter.subject.contains(query, ignoreCase = true)
            },
        )
    }

    override fun counts(): Flow<LoadState<LetterCounts>> = all.map { LoadState.Content(LetterCounts(it.count { l -> l.isUnread }, it.count { l -> l.needsAction })) }

    override fun letter(id: LetterId): Flow<LoadState<Letter>> =
        all.map { list -> list.firstOrNull { it.id == id }?.let { LoadState.Content(it) } ?: LoadState.Failed(DataError.NotFound) }

    override suspend fun markRead(id: LetterId): DataResult<Unit> {
        calls += "markRead:${id.value}"
        update(id) { it.copy(readAt = Now) }
        return DataResult.Success(Unit)
    }

    override suspend fun markUnread(id: LetterId): DataResult<Unit> {
        calls += "markUnread:${id.value}"
        return result().also { if (it is DataResult.Success) update(id) { letter -> letter.copy(readAt = null) } }
    }

    override suspend fun acknowledge(id: LetterId): DataResult<Unit> {
        calls += "acknowledge:${id.value}"
        return result().also { if (it is DataResult.Success) update(id) { letter -> letter.copy(acknowledgedAt = Now) } }
    }
}

class FakeCircularRepository(circulars: List<Circular> = emptyList()) : CircularRepository {
    val all = MutableStateFlow(circulars)
    val calls = mutableListOf<String>()

    private fun update(id: CircularId, change: (Circular) -> Circular) {
        all.value = all.value.map { if (it.id == id) change(it) else it }
    }

    override fun circulars(filter: CircularFilter, query: String): Flow<LoadState<List<Circular>>> = all.map { list ->
        LoadState.Content(
            list.filter { c ->
                when (filter) {
                    CircularFilter.ALL -> true
                    CircularFilter.UNREAD -> c.isUnread
                    CircularFilter.NEEDS_ACTION -> c.needsAction
                } && c.subject.contains(query, ignoreCase = true)
            },
        )
    }

    override fun counts(): Flow<LoadState<CircularCounts>> = all.map { LoadState.Content(CircularCounts(it.count { c -> c.isUnread }, it.count { c -> c.needsAction })) }

    override fun circular(id: CircularId): Flow<LoadState<Circular>> =
        all.map { list -> list.firstOrNull { it.id == id }?.let { LoadState.Content(it) } ?: LoadState.Failed(DataError.NotFound) }

    override suspend fun markRead(id: CircularId): DataResult<Unit> {
        calls += "markRead:${id.value}"
        update(id) { it.copy(readAt = Now) }
        return DataResult.Success(Unit)
    }

    override suspend fun acknowledge(id: CircularId): DataResult<Unit> {
        calls += "acknowledge:${id.value}"
        update(id) { it.copy(acknowledgedAt = Now) }
        return DataResult.Success(Unit)
    }
}

class FakeBadgeRepository(initial: BadgeCounts = BadgeCounts(0, 0, 0, 0, 0, 0, 0, 0)) : BadgeRepository {
    val counts = MutableStateFlow(initial)

    override fun counts(): Flow<BadgeCounts> = counts
}

class FakeDirectoryRepository(
    val people: MutableStateFlow<LoadState<List<Person>>> = MutableStateFlow(LoadState.Content(Everyone)),
) : DirectoryRepository {
    override fun people(query: String, departmentId: DepartmentId?): Flow<LoadState<List<Person>>> = people

    override fun departments(): Flow<LoadState<List<Department>>> = MutableStateFlow(LoadState.Content(Departments))

    override fun roles(): Flow<LoadState<List<Role>>> = MutableStateFlow(LoadState.Content(Roles))

    override suspend fun person(userNo: UserNo): DataResult<Person> =
        Everyone.firstOrNull { it.userNo == userNo }?.let { DataResult.Success(it) } ?: DataResult.Failure(DataError.NotFound)
}

/** Only recent files and upload are used by the inbox; the rest of the interface is never called. */
class StubDocumentsRepository(val recent: List<FileItem> = emptyList()) : DocumentsRepository {
    override fun recentFiles(limit: Int): Flow<LoadState<List<FileItem>>> = MutableStateFlow(LoadState.Content(recent.take(limit)))

    override fun folder(id: FolderId, sortBy: SortBy, direction: SortDirection, filter: ItemFilter): Flow<LoadState<FolderContent>> = unused()

    override fun file(id: FileId): Flow<LoadState<FileDetail>> = unused()

    override fun versions(id: FileId): Flow<LoadState<List<FileVersion>>> = unused()

    override fun activity(id: FileId): Flow<LoadState<List<FileActivity>>> = unused()

    val uploaded = mutableListOf<UploadItem>()
    var uploadError: DataError? = null
    var uploadGate: CompletableDeferred<Unit>? = null

    override fun upload(item: UploadItem, destination: FolderId): Flow<UploadState> = flow {
        emit(UploadState.Progress(0f))
        uploadGate?.await()
        val error = uploadError
        if (error != null) {
            emit(UploadState.Failed(error))
        } else {
            uploaded += item
            emit(UploadState.Done(fileItem("up-${uploaded.size}", item.name, item.sizeBytes)))
        }
    }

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

    private fun <T> unused(): T = error("Not used by the inbox tests")
}

class FakeSearchRepository(private val files: List<FileItem> = emptyList()) : SearchRepository {
    val queries = mutableListOf<String>()

    override fun search(query: String, scope: SearchScope, kind: SearchKind): Flow<LoadState<SearchResults>> {
        queries += query
        val hits = files.filter { it.name.contains(query, ignoreCase = true) }.map { com.edmsplus.mobile.core.domain.documents.FileHit(it, "Docs", emptyList()) }
        return MutableStateFlow(LoadState.Content(SearchResults(query, emptyList(), hits, emptyList())))
    }

    override fun recentSearches(): Flow<List<String>> = MutableStateFlow(emptyList())

    override suspend fun addRecent(query: String) = Unit

    override suspend fun removeRecent(query: String) = Unit

    override suspend fun clearRecent() = Unit
}

fun fileItem(id: String, name: String, size: Long = 2048): FileItem = FileItem(
    id = FileId(id),
    name = name,
    kind = com.edmsplus.mobile.core.domain.documents.FileKind.PDF,
    sizeBytes = size,
    folderId = FolderId("root"),
    createdAt = Now,
    modifiedAt = Now,
    modifiedBy = Me,
    owner = Me,
    version = 1,
    permissions = com.edmsplus.mobile.core.domain.documents.ItemPermissions(
        com.edmsplus.mobile.core.domain.documents.AccessLevel.OWNER, true, true, true, true, true,
    ),
)
