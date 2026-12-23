package com.edmsplus.mobile.core.navigation

import kotlinx.serialization.Serializable

/** feature:documents. New folder, delete and share are sheets of their host screens, not keys. */
@Serializable
data object DocumentsRoot : TabRoot {
    override val tab: Tab get() = Tab.Documents
}

@Serializable
data class Folder(val folderId: String) : EdmsKey

@Serializable
data class FileDetail(val fileId: String) : EdmsKey

/** Full-screen preview. [versionId] is null for the current version. Also opens attachments from memos and workflows. */
@Serializable
data class Preview(val fileId: String, val versionId: String? = null) : EdmsKey

/** Upload review and progress. The picked sources are handed over outside the key (they are not ids). */
@Serializable
data class Upload(val destinationFolderId: String? = null) : EdmsKey

/** Document scanner, page review, then upload as one PDF. */
@Serializable
data class ScanDocument(val destinationFolderId: String? = null) : EdmsKey

@Serializable
data object Search : EdmsKey

/** Destination chooser shared by move, copy and upload. [excludeItemId] is the item being moved, so it cannot go inside itself. */
@Serializable
data class FolderPicker(
    /** Echoed back in [FolderPicked] so the caller recognises its own answer. */
    val requestId: String,
    val purpose: FolderPickerPurpose,
    val startFolderId: String? = null,
    val excludeItemId: String? = null,
) : EdmsKey

@Serializable
enum class FolderPickerPurpose { Move, Copy, UploadDestination }
