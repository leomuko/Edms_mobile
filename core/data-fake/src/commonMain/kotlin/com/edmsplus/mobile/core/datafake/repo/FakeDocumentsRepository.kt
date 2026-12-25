package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.Scenario
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.MemoPdf
import com.edmsplus.mobile.core.datafake.store.SampleContent
import com.edmsplus.mobile.core.datafake.store.WorkspaceData
import com.edmsplus.mobile.core.datafake.store.addActivity
import com.edmsplus.mobile.core.datafake.store.breadcrumbs
import com.edmsplus.mobile.core.datafake.store.file
import com.edmsplus.mobile.core.datafake.store.folder
import com.edmsplus.mobile.core.datafake.store.isInside
import com.edmsplus.mobile.core.datafake.store.moveFileToBin
import com.edmsplus.mobile.core.datafake.store.moveFolderToBin
import com.edmsplus.mobile.core.datafake.store.numberedName
import com.edmsplus.mobile.core.datafake.store.restoreFromBin
import com.edmsplus.mobile.core.datafake.store.siblingNames
import com.edmsplus.mobile.core.datafake.store.uniqueName
import com.edmsplus.mobile.core.datafake.store.withCount
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.VersionId
import com.edmsplus.mobile.core.domain.documents.AccessEntry
import com.edmsplus.mobile.core.domain.documents.AccessLevel
import com.edmsplus.mobile.core.domain.documents.ActivityKind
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
import com.edmsplus.mobile.core.domain.documents.ItemNames
import com.edmsplus.mobile.core.domain.documents.ItemPermissions
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.domain.documents.PreviewMode
import com.edmsplus.mobile.core.domain.documents.ShareInfo
import com.edmsplus.mobile.core.domain.documents.SortBy
import com.edmsplus.mobile.core.domain.documents.SortDirection
import com.edmsplus.mobile.core.domain.documents.UploadItem
import com.edmsplus.mobile.core.domain.documents.UploadState
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

internal class FakeDocumentsRepository(private val store: FakeStore) : DocumentsRepository {
    override fun folder(id: FolderId, sortBy: SortBy, direction: SortDirection, filter: ItemFilter): Flow<LoadState<FolderContent>> =
        // Empty scenario: the folder exists but has no children, so deep links still open.
        store.observeEntity { w -> content(w.ws, id, sortBy, direction, filter, emptied = store.scenario.value == Scenario.Empty) }

    private fun content(ws: WorkspaceData, id: FolderId, sortBy: SortBy, direction: SortDirection, filter: ItemFilter, emptied: Boolean): FolderContent? {
        val folder = ws.folder(id) ?: return null
        val subFolders = if (emptied) emptyList() else ws.folders.filter { it.parentId == id }.map(ws::withCount)
        val subFiles = if (emptied) emptyList() else ws.files.filter { it.folderId == id }
        val folderOrder = compareBy<Folder> { it.name.lowercase() }.let {
            when (sortBy) {
                SortBy.MODIFIED -> compareBy<Folder> { f -> f.modifiedAt }
                else -> it
            }
        }
        val fileOrder: Comparator<FileItem> = when (sortBy) {
            SortBy.NAME -> compareBy { it.name.lowercase() }
            SortBy.MODIFIED -> compareBy { it.modifiedAt }
            SortBy.SIZE -> compareBy { it.sizeBytes }
        }
        val folderSorted = subFolders.sortedWith(folderOrder).let { if (direction == SortDirection.DESCENDING && sortBy != SortBy.SIZE) it.reversed() else it }
        val fileSorted = subFiles.sortedWith(fileOrder).let { if (direction == SortDirection.DESCENDING) it.reversed() else it }
        return FolderContent(
            folder = folder,
            breadcrumbs = ws.breadcrumbs(id),
            folders = if (filter == ItemFilter.FILES) emptyList() else folderSorted,
            files = if (filter == ItemFilter.FOLDERS) emptyList() else fileSorted,
            folderCount = subFolders.size,
            fileCount = subFiles.size,
        )
    }

    override fun recentFiles(limit: Int): Flow<LoadState<List<FileItem>>> = store.observe(empty = emptyList()) { w ->
        w.ws.files.filter { it.folderId != null }.sortedByDescending { it.modifiedAt }.take(limit)
    }

    override fun file(id: FileId): Flow<LoadState<FileDetail>> = store.observeEntity { w ->
        w.ws.file(id)?.let { FileDetail(it, w.ws.breadcrumbs(it.folderId ?: FolderId.Root)) }
    }

    override fun versions(id: FileId): Flow<LoadState<List<FileVersion>>> = store.observeEntity { w ->
        w.ws.file(id)?.let { f ->
            w.ws.versions[id] ?: listOf(FileVersion(VersionId("${id.value}-v1"), f.version, f.modifiedAt, f.modifiedBy, null, f.sizeBytes, true))
        }
    }

    override fun activity(id: FileId): Flow<LoadState<List<FileActivity>>> = store.observeEntity { w ->
        w.ws.file(id)?.let { w.ws.activity[id].orEmpty().sortedByDescending { it.at } }
    }

    override fun upload(item: UploadItem, destination: FolderId): Flow<UploadState> = flow {
        store.gate()?.let { emit(UploadState.Failed(it)); return@flow }
        val target = store.world.value.ws.folder(destination)
        if (target == null) {
            emit(UploadState.Failed(DataError.NotFound))
            return@flow
        }
        if (!target.permissions.canEdit) {
            emit(UploadState.Failed(DataError.Forbidden))
            return@flow
        }
        val step = (store.config.latency.delayFor(store.scenario.value).inWholeMilliseconds / 4).milliseconds
        emit(UploadState.Progress(0f))
        val fails = item.name.contains("fail", ignoreCase = true)
        for (i in 1..4) {
            delay(step)
            if (fails && i == 3) {
                emit(UploadState.Failed(DataError.Unknown("The server rejected this file")))
                return@flow
            }
            if (i < 4) emit(UploadState.Progress(i / 4f))
        }
        val now = store.now()
        var created: FileItem? = null
        store.updateWs { ws ->
            val me = store.world.value.me ?: return@updateWs ws
            val name = numberedName(item.name.trim(), ws.siblingNames(destination))
            val file = FileItem(
                FileId(store.newId("fil")), name, FileKind.fromFileName(name), item.sizeBytes, destination, now, now, me, me, 1, ItemPermissions.Owner,
            )
            created = file
            val withFile = ws.copy(
                files = ws.files + file,
                versions = ws.versions + (file.id to listOf(FileVersion(VersionId("${file.id.value}-v1"), 1, now, me, "First upload", file.sizeBytes, true))),
                uploadedContent = (item.content as? FileContent.Bytes)?.let { ws.uploadedContent.keeping(file.id, it) } ?: ws.uploadedContent,
            )
            withFile.addActivity(file.id, FileActivity("up-${file.id.value}", now, me, ActivityKind.UPLOADED, "uploaded this file"))
        }
        emit(UploadState.Progress(1f))
        created?.let { emit(UploadState.Done(it)) }
    }

    override suspend fun createFolder(parent: FolderId, name: String): DataResult<Folder> = store.act {
        val w = store.world.value
        val ws = w.ws
        val parentFolder = ws.folder(parent) ?: return@act DataResult.Failure(DataError.NotFound)
        if (!parentFolder.permissions.canEdit) return@act DataResult.Failure(DataError.Forbidden)
        ItemNames.validate(name, ws.folders.filter { it.parentId == parent }.map { it.name })?.let {
            return@act DataResult.Failure(DataError.Validation(mapOf("name" to ItemNames.message(it))))
        }
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val folder = Folder(FolderId(store.newId("fld")), name.trim(), parent, store.now(), me, 0, ItemPermissions.Owner)
        store.updateWs { it.copy(folders = it.folders + folder) }
        DataResult.Success(folder)
    }

    override suspend fun rename(item: ItemRef, newName: String): DataResult<Unit> = store.act {
        val ws = store.world.value.ws
        val now = store.now()
        when (item) {
            is ItemRef.Folder -> {
                val f = ws.folder(item.id) ?: return@act DataResult.Failure(DataError.NotFound)
                if (!f.permissions.canEdit || f.id == FolderId.Root) return@act DataResult.Failure(DataError.Forbidden)
                ItemNames.validate(newName, ws.siblingNames(f.parentId ?: FolderId.Root, except = item))?.let {
                    return@act DataResult.Failure(DataError.Validation(mapOf("name" to ItemNames.message(it))))
                }
                store.updateWs { d -> d.copy(folders = d.folders.map { if (it.id == f.id) it.copy(name = newName.trim(), modifiedAt = now) else it }) }
            }
            is ItemRef.File -> {
                val f = ws.file(item.id) ?: return@act DataResult.Failure(DataError.NotFound)
                if (!f.permissions.canEdit) return@act DataResult.Failure(DataError.Forbidden)
                ItemNames.validate(newName, ws.siblingNames(f.folderId ?: FolderId.Root, except = item))?.let {
                    return@act DataResult.Failure(DataError.Validation(mapOf("name" to ItemNames.message(it))))
                }
                val me = store.world.value.me
                store.updateWs { d ->
                    val renamed = d.copy(files = d.files.map { if (it.id == f.id) it.copy(name = newName.trim(), kind = FileKind.fromFileName(newName), modifiedAt = now) else it })
                    if (me != null) renamed.addActivity(f.id, FileActivity("rn-${now.toEpochMilliseconds()}", now, me, ActivityKind.RENAMED, "renamed this file from ${f.name}")) else renamed
                }
            }
        }
        DataResult.Success(Unit)
    }

    override suspend fun checkDestination(items: List<ItemRef>, destination: FolderId): DestinationCheck =
        checkNow(store.world.value.ws, items, destination)

    private fun checkNow(ws: WorkspaceData, items: List<ItemRef>, destination: FolderId): DestinationCheck {
        val dest = ws.folder(destination) ?: return DestinationCheck.NoPermission
        if (!dest.permissions.canEdit) return DestinationCheck.NoPermission
        for (item in items) {
            when (item) {
                is ItemRef.Folder -> if (ws.isInside(destination, item.id)) return DestinationCheck.InsideItself
                is ItemRef.File -> Unit
            }
        }
        val allHere = items.isNotEmpty() && items.all { ref ->
            when (ref) {
                is ItemRef.Folder -> ws.folders.firstOrNull { it.id == ref.id }?.parentId == destination
                is ItemRef.File -> ws.file(ref.id)?.folderId == destination
            }
        }
        return if (allHere) DestinationCheck.SameFolder else DestinationCheck.Allowed
    }

    override suspend fun move(items: List<ItemRef>, destination: FolderId): DataResult<Unit> = store.act {
        val ws = store.world.value.ws
        if (items.any { ref -> ws.itemPermissions(ref)?.canEdit == false }) return@act DataResult.Failure(DataError.Forbidden)
        when (checkNow(ws, items, destination)) {
            DestinationCheck.Allowed -> Unit
            DestinationCheck.NoPermission -> return@act DataResult.Failure(DataError.Forbidden)
            else -> return@act DataResult.Failure(DataError.Validation(mapOf("destination" to "This item can't be moved here")))
        }
        val now = store.now()
        store.updateWs { d ->
            d.copy(
                folders = d.folders.map { f -> if (items.contains(ItemRef.Folder(f.id))) f.copy(parentId = destination, modifiedAt = now) else f },
                files = d.files.map { f -> if (items.contains(ItemRef.File(f.id))) f.copy(folderId = destination, modifiedAt = now) else f },
            )
        }
        val me = store.world.value.me
        if (me != null) items.filterIsInstance<ItemRef.File>().forEach { ref ->
            store.updateWs { it.addActivity(ref.id, FileActivity("mv-${ref.id.value}-${now.toEpochMilliseconds()}", now, me, ActivityKind.MOVED, "moved this file to ${it.folder(destination)?.name}")) }
        }
        DataResult.Success(Unit)
    }

    override suspend fun copy(items: List<ItemRef>, destination: FolderId): DataResult<Unit> = store.act {
        val ws = store.world.value.ws
        val dest = ws.folder(destination) ?: return@act DataResult.Failure(DataError.NotFound)
        if (!dest.permissions.canEdit) return@act DataResult.Failure(DataError.Forbidden)
        val me = store.world.value.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val now = store.now()
        store.updateWs { d ->
            var current = d
            for (item in items) current = when (item) {
                is ItemRef.File -> current.copyFile(item.id, destination, me, now)
                is ItemRef.Folder -> current.copyFolder(item.id, destination, me, now)
            }
            current
        }
        DataResult.Success(Unit)
    }

    private fun WorkspaceData.copyFile(id: FileId, destination: FolderId, me: com.edmsplus.mobile.core.domain.people.Person, now: kotlin.time.Instant): WorkspaceData {
        val source = file(id) ?: return this
        val copy = source.copy(
            id = FileId(store.newId("fil")), name = uniqueName(source.name, siblingNames(destination)), folderId = destination,
            createdAt = now, modifiedAt = now, modifiedBy = me, owner = me, version = 1, permissions = ItemPermissions.Owner,
        )
        val withFile = copy(files = files + copy, uploadedContent = uploadedContent[id]?.let { uploadedContent + (copy.id to it) } ?: uploadedContent)
        return withFile.addActivity(copy.id, FileActivity("cp-${copy.id.value}", now, me, ActivityKind.COPIED, "copied this file from ${source.name}"))
    }

    private fun WorkspaceData.copyFolder(id: FolderId, destination: FolderId, me: com.edmsplus.mobile.core.domain.people.Person, now: kotlin.time.Instant): WorkspaceData {
        val source = folders.firstOrNull { it.id == id } ?: return this
        val newId = FolderId(store.newId("fld"))
        var current = copy(folders = folders + source.copy(id = newId, name = uniqueName(source.name, siblingNames(destination)), parentId = destination, modifiedAt = now, modifiedBy = me, permissions = ItemPermissions.Owner))
        // Copy children from the original data so a folder copied into itself terminates.
        folders.filter { it.parentId == id }.forEach { current = current.copyFolderFrom(this, it.id, newId, me, now) }
        files.filter { it.folderId == id }.forEach { current = current.copyFile(it.id, newId, me, now) }
        return current
    }

    private fun WorkspaceData.copyFolderFrom(original: WorkspaceData, id: FolderId, destination: FolderId, me: com.edmsplus.mobile.core.domain.people.Person, now: kotlin.time.Instant): WorkspaceData {
        val source = original.folders.first { it.id == id }
        val newId = FolderId(store.newId("fld"))
        var current = copy(folders = folders + source.copy(id = newId, parentId = destination, modifiedAt = now, modifiedBy = me, permissions = ItemPermissions.Owner))
        original.folders.filter { it.parentId == id }.forEach { current = current.copyFolderFrom(original, it.id, newId, me, now) }
        original.files.filter { it.folderId == id }.forEach { f ->
            current = current.copy(files = current.files + f.copy(id = FileId(store.newId("fil")), folderId = newId, createdAt = now, modifiedAt = now, modifiedBy = me, owner = me, version = 1, permissions = ItemPermissions.Owner))
        }
        return current
    }

    override suspend fun delete(items: List<ItemRef>): DataResult<Unit> = store.act {
        val w = store.world.value
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        if (items.any { w.ws.itemPermissions(it) == null }) return@act DataResult.Failure(DataError.NotFound)
        if (items.any { w.ws.itemPermissions(it)?.canDelete == false }) return@act DataResult.Failure(DataError.Forbidden)
        val now = store.now()
        store.updateWs { d ->
            items.fold(d) { acc, ref ->
                when (ref) {
                    is ItemRef.Folder -> if (acc.folders.any { it.id == ref.id }) acc.moveFolderToBin(ref.id, me, now) else acc
                    is ItemRef.File -> if (acc.files.any { it.id == ref.id }) acc.moveFileToBin(ref.id, me, now) else acc
                }
            }
        }
        DataResult.Success(Unit)
    }

    override suspend fun undoDelete(items: List<ItemRef>): DataResult<Unit> = store.act {
        val me = store.world.value.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val now = store.now()
        store.updateWs { d ->
            items.fold(d) { acc, ref ->
                val entry = acc.deleted.firstOrNull { it.meta.id.value == ref.raw }
                if (entry == null) acc else acc.restoreFromBin(entry, me, now)
            }
        }
        DataResult.Success(Unit)
    }

    override suspend fun previewOf(fileId: FileId, versionId: VersionId?): DataResult<FilePreview> = store.act {
        val ws = store.world.value.ws
        val file = ws.file(fileId) ?: return@act DataResult.Failure(DataError.NotFound)
        val bytes = ws.contentOf(file)
        DataResult.Success(
            when (file.kind.previewMode) {
                PreviewMode.PDF -> FilePreview.Pdf(bytes)
                PreviewMode.IMAGE -> FilePreview.Image(bytes)
                PreviewMode.TEXT -> FilePreview.Text(bytes.bytes.decodeToString())
                PreviewMode.EXTERNAL -> FilePreview.External(file.kind)
            },
        )
    }

    override suspend fun content(fileId: FileId, versionId: VersionId?): DataResult<FileContent.Bytes> = store.act {
        val ws = store.world.value.ws
        val file = ws.file(fileId) ?: return@act DataResult.Failure(DataError.NotFound)
        if (!file.permissions.canDownload) return@act DataResult.Failure(DataError.Forbidden)
        DataResult.Success(ws.contentOf(file))
    }

    override suspend fun shareInfo(fileId: FileId): DataResult<ShareInfo> = store.act {
        val ws = store.world.value.ws
        val file = ws.file(fileId) ?: return@act DataResult.Failure(DataError.NotFound)
        val people = (listOf(file.owner) + ws.people.filter { it.department == file.owner.department }.take(3)).distinct()
            .mapIndexed { i, p -> AccessEntry(p, if (i == 0) AccessLevel.OWNER else AccessLevel.VIEW) }
        val permitted = file.permissions.canCopyLink
        DataResult.Success(
            ShareInfo(
                // ASSUMPTION(api): links look like this; the collection documents sharing but not link format.
                link = if (permitted) "https://edms.example.com/files/${file.id.value}" else null,
                linkUnavailableReason = if (permitted) null else "You don't have permission to share this file",
                people = people,
            ),
        )
    }
}

private fun WorkspaceData.itemPermissions(ref: ItemRef): ItemPermissions? = when (ref) {
    is ItemRef.Folder -> folders.firstOrNull { it.id == ref.id }?.permissions
    is ItemRef.File -> files.firstOrNull { it.id == ref.id }?.permissions
}

/** A memo's PDF shows that memo; any other file shows its upload or a sample. */
private fun WorkspaceData.contentOf(file: FileItem): FileContent.Bytes =
    memos.firstOrNull { it.pdfFileId == file.id }?.let(MemoPdf::content) ?: SampleContent.bytes(file, uploadedContent[file.id])

/** Adds an uploaded file, letting go of the oldest so the demo never holds more than [MAX_UPLOADED_BYTES]. Those then show sample content. */
private fun Map<FileId, FileContent.Bytes>.keeping(id: FileId, content: FileContent.Bytes): Map<FileId, FileContent.Bytes> {
    if (content.bytes.size > MAX_UPLOADED_BYTES) return this
    var room = MAX_UPLOADED_BYTES - content.bytes.size
    val kept = entries.toList().asReversed().takeWhile { (_, old) ->
        room -= old.bytes.size
        room >= 0
    }
    return kept.reversed().associate { it.toPair() } + (id to content)
}

private const val MAX_UPLOADED_BYTES = 32 * 1024 * 1024
