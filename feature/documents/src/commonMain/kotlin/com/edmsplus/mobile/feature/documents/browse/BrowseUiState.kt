package com.edmsplus.mobile.feature.documents.browse

import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.DestinationCheck
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.FileNameParts
import com.edmsplus.mobile.core.domain.documents.Folder
import com.edmsplus.mobile.core.domain.documents.FolderContent
import com.edmsplus.mobile.core.domain.documents.ItemFilter
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.domain.documents.NameError
import com.edmsplus.mobile.core.domain.documents.SortBy
import com.edmsplus.mobile.core.domain.documents.SortDirection
import com.edmsplus.mobile.core.domain.profile.DocumentsLayout

/** The name box of the New folder and Rename sheets. The error shows once the user has typed. */
data class NameField(
    val text: String = "",
    /** A file's extension, shown but not editable. Empty for folders. */
    val extension: String = "",
    val error: NameError? = null,
    /** A message from the repository, for example when someone else just used the name. */
    val serverError: String? = null,
    val submitting: Boolean = false,
) {
    val fullName: String get() = FileNameParts(text, extension).fullName

    /** What the box holds after typing [text]. */
    fun typed(text: String, siblings: Collection<String>): NameField =
        NameField(text, extension, FileNameParts(text, extension).validate(siblings))

    companion object {
        /** Rename starts from the current name. ASSUMPTION(api): rename takes the whole name, extension included. */
        fun forFile(name: String): NameField = FileNameParts.of(name).let { NameField(it.base, it.extension) }
    }
}

sealed interface BrowseDialog {
    data object Add : BrowseDialog
    data object Sort : BrowseDialog
    data object NewFolder : BrowseDialog
    data class Rename(val item: ItemRef, val originalName: String) : BrowseDialog
    data class Delete(val items: List<ItemRef>, val count: Int, val firstName: String) : BrowseDialog
    data class Details(val folder: Folder) : BrowseDialog
    data class MoveBlocked(val names: List<String>, val destinationName: String) : BrowseDialog
}

/** Uploads the user has not dismissed, counted for the banner. */
data class UploadStatus(val uploading: Int, val failed: Int)

/** The root and every folder share this state; [recent] is only loaded for the root. */
data class BrowseUiState(
    val folderId: FolderId,
    val content: LoadState<FolderContent> = LoadState.Loading,
    val recent: LoadState<List<FileItem>> = LoadState.Loading,
    val sortBy: SortBy = SortBy.NAME,
    val direction: SortDirection = SortDirection.ASCENDING,
    val layout: DocumentsLayout = DocumentsLayout.LIST,
    val filter: ItemFilter = ItemFilter.ALL,
    val selection: Set<ItemRef> = emptySet(),
    val dialog: BrowseDialog? = null,
    val nameField: NameField = NameField(),
    /** A move, copy or delete is running; further requests are ignored. */
    val busy: Boolean = false,
    val uploads: UploadStatus? = null,
) {
    val isRoot: Boolean get() = folderId == FolderId.Root
    val selecting: Boolean get() = selection.isNotEmpty()
    val loadedContent: FolderContent? get() = (content as? LoadState.Content)?.value
}

sealed interface BrowseAction {
    data object Retry : BrowseAction
    data object OpenSearch : BrowseAction
    data class OpenFolder(val id: FolderId) : BrowseAction
    data class OpenFile(val id: FileId) : BrowseAction
    data class OpenCrumb(val id: FolderId) : BrowseAction
    data class SetFilter(val filter: ItemFilter) : BrowseAction
    data class SetSort(val by: SortBy, val direction: SortDirection) : BrowseAction
    data class SetLayout(val layout: DocumentsLayout) : BrowseAction
    data class ToggleSelect(val item: ItemRef) : BrowseAction
    data object SelectAll : BrowseAction
    data object ClearSelection : BrowseAction
    data class ShowDialog(val dialog: BrowseDialog) : BrowseAction
    data object DismissDialog : BrowseAction
    data object UploadFiles : BrowseAction
    data object UploadPhotos : BrowseAction
    data object ScanDocument : BrowseAction
    data class NameChanged(val text: String) : BrowseAction
    data object SubmitName : BrowseAction
    /** Move or copy the selection, or the items given (a single row menu, or the current folder). */
    data class StartMove(val items: List<ItemRef>) : BrowseAction
    data class StartCopy(val items: List<ItemRef>) : BrowseAction
    data class ConfirmDelete(val items: List<ItemRef>) : BrowseAction
    data object Delete : BrowseAction
    data object ViewUploads : BrowseAction
    data object DismissUploads : BrowseAction
    data class UndoDelete(val items: List<ItemRef>, val firstName: String) : BrowseAction
}

sealed interface BrowseMessage {
    data class FolderCreated(val name: String) : BrowseMessage
    data class Renamed(val name: String) : BrowseMessage
    data class Moved(val count: Int, val firstName: String, val destination: String) : BrowseMessage
    data class Copied(val count: Int, val firstName: String, val destination: String) : BrowseMessage
    data class Deleted(val count: Int, val firstName: String, val undo: List<ItemRef>) : BrowseMessage
    data class Restored(val count: Int, val firstName: String) : BrowseMessage
    data class Refused(val reason: DestinationCheck) : BrowseMessage
    data class Failed(val error: DataError) : BrowseMessage
}

sealed interface BrowseEffect {
    data class Navigate(val key: NavKey) : BrowseEffect
    /** The Route opens the system picker, hands the result to Upload and navigates there. */
    data class PickSources(val photos: Boolean, val destination: FolderId) : BrowseEffect
    data class Message(val message: BrowseMessage) : BrowseEffect
    /** The folder this screen shows is gone (moved to the bin from its own menu). */
    data object Close : BrowseEffect
}
