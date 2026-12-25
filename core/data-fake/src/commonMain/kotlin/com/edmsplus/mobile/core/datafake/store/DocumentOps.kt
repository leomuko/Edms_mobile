package com.edmsplus.mobile.core.datafake.store

import com.edmsplus.mobile.core.domain.DeletedItemId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.ActivityKind
import com.edmsplus.mobile.core.domain.documents.FileActivity
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.Folder
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.tools.DeletedItem
import com.edmsplus.mobile.core.domain.tools.Protection
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** Pure changes to the document tree, shared by the documents and recycle bin repositories. */
internal fun WorkspaceData.addActivity(file: FileId, entry: FileActivity): WorkspaceData =
    copy(activity = activity + (file to (listOf(entry) + activity[file].orEmpty())))

/** Takes a folder or file out of the tree into the recycle bin. */
internal fun WorkspaceData.moveFolderToBin(id: FolderId, by: Person, now: Instant): WorkspaceData {
    val folder = folders.first { it.id == id }
    val (subFolders, subFiles) = subtree(id)
    val ids = subFolders.map { it.id }.toSet()
    val meta = DeletedItem(
        DeletedItemId(id.value), folder.name, true, null, null, withCount(folder).itemCount,
        pathString(folder.parentId ?: FolderId.Root), by, now, now + 30.days, null,
    )
    return copy(
        folders = folders.filter { it.id !in ids },
        files = files.filter { it.id !in subFiles.map(FileItem::id).toSet() },
        deleted = listOf(DeletedEntry(meta, subFolders, subFiles, folder.parentId)) + deleted,
    )
}

internal fun WorkspaceData.moveFileToBin(id: FileId, by: Person, now: Instant): WorkspaceData {
    val file = files.first { it.id == id }
    val parent = file.folderId ?: FolderId.Root
    val meta = DeletedItem(
        DeletedItemId(id.value), file.name, false, file.kind, file.sizeBytes, null, pathString(parent), by, now, now + 30.days, null,
    )
    return copy(files = files.filter { it.id != id }, deleted = listOf(DeletedEntry(meta, emptyList(), listOf(file), parent)) + deleted)
}

/** Brings a bin entry back. When the original folder is gone it goes to the top level. */
internal fun WorkspaceData.restoreFromBin(entry: DeletedEntry, by: Person, now: Instant): WorkspaceData {
    val parent = entry.originalParent?.takeIf { p -> folders.any { it.id == p } } ?: FolderId.Root
    val takenNames = siblingNames(parent)
    val topFolder: Folder? = entry.folders.firstOrNull { it.id.value == entry.meta.id.value }
    val restoredFolders = entry.folders.map { f ->
        if (f === topFolder) f.copy(parentId = parent, name = uniqueName(f.name, takenNames, "restored"), modifiedAt = now) else f
    }
    val restoredFiles = entry.files.map { f ->
        if (entry.folders.isEmpty()) f.copy(folderId = parent, name = uniqueName(f.name, takenNames, "restored"), modifiedAt = now) else f
    }
    val restored = copy(
        folders = folders + restoredFolders,
        files = files + restoredFiles,
        deleted = deleted.filter { it.meta.id != entry.meta.id },
    )
    return restoredFiles.firstOrNull().takeIf { entry.folders.isEmpty() }?.let { f ->
        restored.addActivity(f.id, FileActivity("restore-${f.id.value}-${now.toEpochMilliseconds()}", now, by, ActivityKind.RESTORED, "restored this file from the recycle bin"))
    } ?: restored
}

internal val DeletedEntry.isProtected: Boolean get() = meta.protection != null

internal fun Protection.reason(): String = when (this) {
    is Protection.LegalHold -> "Legal hold ${caseReference}"
    is Protection.Retention -> "Retention period"
}
