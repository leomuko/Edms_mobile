package com.edmsplus.mobile.feature.documents

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.VersionId
import com.edmsplus.mobile.core.domain.documents.DestinationCheck
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.FileActivity
import com.edmsplus.mobile.core.domain.documents.FileDetail
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.documents.FilePreview
import com.edmsplus.mobile.core.domain.documents.FileVersion
import com.edmsplus.mobile.core.domain.documents.Folder
import com.edmsplus.mobile.core.domain.documents.FolderContent
import com.edmsplus.mobile.core.domain.documents.ItemFilter
import com.edmsplus.mobile.core.domain.documents.ItemPermissions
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
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.profile.AppPreferences
import com.edmsplus.mobile.core.domain.profile.AppTheme
import com.edmsplus.mobile.core.domain.profile.DocumentsLayout
import com.edmsplus.mobile.core.domain.profile.NotificationPreferences
import com.edmsplus.mobile.core.domain.profile.PreferencesRepository
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update

internal val Amara = Person(UserNo(1), "Amara Okello", "amara.okello@example.com", "Operations Manager", "Operations", DepartmentId(1), 1)
private val Then = Instant.fromEpochMilliseconds(1_700_000_000_000)

internal fun folder(
    id: String,
    name: String = id,
    parent: String? = "root",
    permissions: ItemPermissions = ItemPermissions.Owner,
    items: Int = 0,
) = Folder(FolderId(id), name, parent?.let(::FolderId), Then, Amara, items, permissions)

internal fun file(
    id: String,
    name: String = "$id.pdf",
    folder: String? = "root",
    permissions: ItemPermissions = ItemPermissions.Owner,
    size: Long = 1_000,
) = FileItem(FileId(id), name, FileKind.fromFileName(name), size, folder?.let(::FolderId), Then, Then, Amara, Amara, 1, permissions)

internal fun content(
    current: Folder = folder("root", "Documents", parent = null),
    folders: List<Folder> = emptyList(),
    files: List<FileItem> = emptyList(),
) = FolderContent(current, emptyList(), folders, files, folders.size, files.size)

/** One subscription to [FakeDocumentsRepository.folder], so a test can push new states into it. */
internal class FolderCall(
    val id: FolderId,
    val sortBy: SortBy,
    val direction: SortDirection,
    val filter: ItemFilter,
    val flow: MutableStateFlow<LoadState<FolderContent>>,
)

internal class FakeDocumentsRepository : DocumentsRepository {
    /** What a folder shows when first subscribed. */
    val world = mutableMapOf<FolderId, LoadState<FolderContent>>()
    val calls = mutableListOf<FolderCall>()
    val moved = mutableListOf<Pair<List<ItemRef>, FolderId>>()
    val copied = mutableListOf<Pair<List<ItemRef>, FolderId>>()
    val deleted = mutableListOf<List<ItemRef>>()
    val undone = mutableListOf<List<ItemRef>>()
    val created = mutableListOf<Pair<FolderId, String>>()
    val renamed = mutableListOf<Pair<ItemRef, String>>()
    val uploads = mutableMapOf<String, (UploadItem) -> Flow<UploadState>>()
    var destinationCheck: (List<ItemRef>, FolderId) -> DestinationCheck = { _, _ -> DestinationCheck.Allowed }
    var failNextAction: DataError? = null
    var createFolderResult: ((String) -> DataResult<Folder>)? = null
    var uploadDefault: (UploadItem) -> Flow<UploadState> = { flowOf(UploadState.Progress(1f)) }
    val files = MutableStateFlow<LoadState<FileDetail>>(LoadState.Loading)
    var preview: DataResult<FilePreview> = DataResult.Failure(DataError.NotFound)
    var contentResult: DataResult<FileContent.Bytes> = DataResult.Success(FileContent.Bytes(ByteArray(3), "application/pdf"))
    var shareInfoResult: DataResult<ShareInfo> = DataResult.Success(ShareInfo(null, null, emptyList()))

    private fun <T> action(value: T): DataResult<T> = failNextAction?.let { error ->
        failNextAction = null
        DataResult.Failure(error)
    } ?: DataResult.Success(value)

    override fun folder(id: FolderId, sortBy: SortBy, direction: SortDirection, filter: ItemFilter): Flow<LoadState<FolderContent>> {
        val call = FolderCall(id, sortBy, direction, filter, MutableStateFlow(world[id] ?: LoadState.Failed(DataError.NotFound)))
        calls += call
        return call.flow
    }

    override fun recentFiles(limit: Int): Flow<LoadState<List<FileItem>>> = flowOf(LoadState.Content(emptyList()))
    override fun file(id: FileId): Flow<LoadState<FileDetail>> = files
    override fun versions(id: FileId): Flow<LoadState<List<FileVersion>>> = flowOf(LoadState.Content(emptyList()))
    override fun activity(id: FileId): Flow<LoadState<List<FileActivity>>> = emptyFlow()
    override fun upload(item: UploadItem, destination: FolderId): Flow<UploadState> = (uploads[item.name] ?: uploadDefault)(item)

    override suspend fun createFolder(parent: FolderId, name: String): DataResult<Folder> {
        created += parent to name
        return createFolderResult?.invoke(name) ?: action(folder("new-$name", name, parent.value))
    }

    override suspend fun rename(item: ItemRef, newName: String): DataResult<Unit> {
        renamed += item to newName
        return action(Unit)
    }

    override suspend fun move(items: List<ItemRef>, destination: FolderId): DataResult<Unit> {
        moved += items to destination
        return action(Unit)
    }

    override suspend fun copy(items: List<ItemRef>, destination: FolderId): DataResult<Unit> {
        copied += items to destination
        return action(Unit)
    }

    override suspend fun delete(items: List<ItemRef>): DataResult<Unit> {
        deleted += items
        return action(Unit)
    }

    override suspend fun undoDelete(items: List<ItemRef>): DataResult<Unit> {
        undone += items
        return action(Unit)
    }

    override suspend fun checkDestination(items: List<ItemRef>, destination: FolderId) = destinationCheck(items, destination)
    override suspend fun previewOf(fileId: FileId, versionId: VersionId?): DataResult<FilePreview> = preview
    override suspend fun content(fileId: FileId, versionId: VersionId?): DataResult<FileContent.Bytes> = contentResult

    override suspend fun shareInfo(fileId: FileId): DataResult<ShareInfo> = shareInfoResult
}

internal class FakePreferences(initial: AppPreferences = AppPreferences()) : PreferencesRepository {
    private val _prefs = MutableStateFlow(initial)
    override val appPreferences: StateFlow<AppPreferences> = _prefs.asStateFlow()

    override suspend fun setTheme(theme: AppTheme) = _prefs.update { it.copy(theme = theme) }
    override suspend fun setBiometricLock(enabled: Boolean) = _prefs.update { it.copy(biometricLock = enabled) }
    override suspend fun setDocumentsLayout(layout: DocumentsLayout) = _prefs.update { it.copy(documentsLayout = layout) }
    override suspend fun setDocumentsSort(by: SortBy, direction: SortDirection) =
        _prefs.update { it.copy(documentsSortBy = by, documentsSortDirection = direction) }

    override fun notificationPreferences(): Flow<LoadState<NotificationPreferences>> = emptyFlow()
    override suspend fun updateNotificationPreferences(update: (NotificationPreferences) -> NotificationPreferences): DataResult<Unit> =
        DataResult.Success(Unit)
}

internal class SearchCall(val query: String, val scope: SearchScope, val kind: SearchKind)

internal class FakeSearchRepository : SearchRepository {
    val calls = mutableListOf<SearchCall>()
    val recents = MutableStateFlow(emptyList<String>())
    var results: (String) -> SearchResults = { SearchResults(it, emptyList(), emptyList(), emptyList()) }

    override fun search(query: String, scope: SearchScope, kind: SearchKind): Flow<LoadState<SearchResults>> {
        calls += SearchCall(query, scope, kind)
        return flowOf(LoadState.Content(results(query)))
    }

    override fun recentSearches(): Flow<List<String>> = recents
    override suspend fun addRecent(query: String) = recents.update { listOf(query) + it.filter { q -> q != query } }
    override suspend fun removeRecent(query: String) = recents.update { it - query }
    override suspend fun clearRecent() = recents.update { emptyList() }
}
