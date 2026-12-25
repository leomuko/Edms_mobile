package com.edmsplus.mobile.core.domain.documents

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.VersionId
import kotlinx.coroutines.flow.Flow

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
            // Dots alone name nothing, and "." and ".." mean a folder itself and its parent.
            trimmed.all { it == '.' } -> NameError.EMPTY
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
