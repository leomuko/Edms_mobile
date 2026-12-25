package com.edmsplus.mobile.core.datafake.store

import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.Breadcrumb
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.Folder
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.domain.people.Person

internal fun WorkspaceData.folder(id: FolderId): Folder? = folders.firstOrNull { it.id == id }?.let(::withCount)

internal fun WorkspaceData.file(id: FileId): FileItem? = files.firstOrNull { it.id == id }

internal fun WorkspaceData.person(userNo: com.edmsplus.mobile.core.domain.UserNo): Person? = people.firstOrNull { it.userNo == userNo }

internal fun WorkspaceData.withCount(folder: Folder): Folder =
    folder.copy(itemCount = folders.count { it.parentId == folder.id } + files.count { it.folderId == folder.id })

/** Folders from the first level below Documents down to [id]. Empty for the root. */
internal fun WorkspaceData.breadcrumbs(id: FolderId): List<Breadcrumb> {
    val chain = ArrayDeque<Breadcrumb>()
    var current = folders.firstOrNull { it.id == id }
    var guard = 0
    while (current != null && current.id != FolderId.Root && guard++ < 50) {
        chain.addFirst(Breadcrumb(current.id, current.name))
        current = current.parentId?.let { parent -> folders.firstOrNull { it.id == parent } }
    }
    return chain.toList()
}

/** "Finance / Budgets"; "Documents" at the top. */
internal fun WorkspaceData.pathString(id: FolderId): String =
    breadcrumbs(id).joinToString(" / ") { it.name }.ifEmpty { "Documents" }

internal fun WorkspaceData.isInside(candidate: FolderId, ancestor: FolderId): Boolean {
    var current: FolderId? = candidate
    var guard = 0
    while (current != null && guard++ < 50) {
        if (current == ancestor) return true
        current = folders.firstOrNull { it.id == current }?.parentId
    }
    return false
}

/** The folder and everything below it. */
internal fun WorkspaceData.subtree(id: FolderId): Pair<List<Folder>, List<FileItem>> {
    val ids = folders.filter { isInside(it.id, id) }
    val idSet = ids.map { it.id }.toSet()
    return ids to files.filter { it.folderId in idSet }
}

internal fun WorkspaceData.siblingNames(parent: FolderId, except: ItemRef? = null): List<String> =
    folders.filter { it.parentId == parent && except != ItemRef.Folder(it.id) }.map { it.name } +
        files.filter { it.folderId == parent && except != ItemRef.File(it.id) }.map { it.name }

/** "Report.pdf" becomes "Report (copy).pdf", then "Report (copy 2).pdf". */
internal fun uniqueName(name: String, taken: Collection<String>, suffix: String = "copy"): String =
    firstFree(name, taken) { n -> if (n == 1) suffix else "$suffix $n" }

/** For uploads: "Report.pdf" becomes "Report (1).pdf", then "Report (2).pdf". */
internal fun numberedName(name: String, taken: Collection<String>): String = firstFree(name, taken, Int::toString)

private fun firstFree(name: String, taken: Collection<String>, label: (Int) -> String): String {
    if (taken.none { it.equals(name, ignoreCase = true) }) return name
    val base = name.substringBeforeLast('.', name)
    val ext = name.substringAfterLast('.', "").let { if (it.isEmpty() || base == name) "" else ".$it" }
    var n = 1
    while (true) {
        val candidate = "$base (${label(n)})$ext"
        if (taken.none { it.equals(candidate, ignoreCase = true) }) return candidate
        n++
    }
}
