package com.edmsplus.mobile.core.domain.documents

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.VersionId
import com.edmsplus.mobile.core.domain.people.Person
import kotlin.time.Instant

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
