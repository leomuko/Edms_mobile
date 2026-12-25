package com.edmsplus.mobile.feature.documents.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.domain.profile.PreferencesRepository
import com.edmsplus.mobile.core.navigation.FileDetail
import com.edmsplus.mobile.core.navigation.FolderPicked
import com.edmsplus.mobile.core.navigation.FolderPicker
import com.edmsplus.mobile.core.navigation.FolderPickerPurpose
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.core.navigation.ScanDocument
import com.edmsplus.mobile.core.navigation.Search
import com.edmsplus.mobile.core.navigation.Upload
import com.edmsplus.mobile.feature.documents.support.DeleteNotice
import com.edmsplus.mobile.feature.documents.support.DeleteNotices
import com.edmsplus.mobile.feature.documents.support.ItemRights
import com.edmsplus.mobile.feature.documents.support.JobState
import com.edmsplus.mobile.feature.documents.support.TransferOutcome
import com.edmsplus.mobile.feature.documents.support.UploadManager
import com.edmsplus.mobile.feature.documents.support.folderKey
import com.edmsplus.mobile.feature.documents.support.nameOf
import com.edmsplus.mobile.feature.documents.support.ref
import com.edmsplus.mobile.feature.documents.support.siblingNames
import com.edmsplus.mobile.feature.documents.support.toFolderId
import com.edmsplus.mobile.feature.documents.support.toKeyArg
import com.edmsplus.mobile.feature.documents.support.transferItems
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Drives the Documents tab root and every folder: they differ only in the recent files strip. */
@OptIn(ExperimentalUuidApi::class, ExperimentalCoroutinesApi::class)
class BrowseViewModel(
    folderId: String,
    private val repository: DocumentsRepository,
    private val preferences: PreferencesRepository,
    private val results: NavResults,
    private val deleteNotices: DeleteNotices,
    private val uploads: UploadManager,
) : ViewModel() {
    private val id = folderId.toFolderId()
    private val _state = MutableStateFlow(BrowseUiState(folderId = id))
    val state: StateFlow<BrowseUiState> = _state.asStateFlow()

    private val _effects = Channel<BrowseEffect>(Channel.BUFFERED)
    val effects: Flow<BrowseEffect> = merge(
        _effects.receiveAsFlow(),
        deleteNotices.notices.map { BrowseEffect.Message(BrowseMessage.Deleted(it.count, it.firstName, it.items)) },
    )

    private val retries = MutableStateFlow(0)
    private var pendingPick: PendingPick? = null

    private class PendingPick(val requestId: String, val items: List<ItemRef>, val purpose: FolderPickerPurpose)

    init {
        observePreferences()
        observeContent()
        observeUploads()
        if (id == FolderId.Root) observeRecent()
        viewModelScope.launch {
            results.of<FolderPicked>().collect { onFolderPicked(it) }
        }
    }

    fun onAction(action: BrowseAction) {
        when (action) {
            BrowseAction.Retry -> retries.update { it + 1 }
            BrowseAction.OpenSearch -> send(BrowseEffect.Navigate(Search))
            is BrowseAction.OpenFolder -> send(BrowseEffect.Navigate(folderKey(action.id)))
            is BrowseAction.OpenFile -> send(BrowseEffect.Navigate(FileDetail(action.id.value)))
            is BrowseAction.OpenCrumb -> send(BrowseEffect.Navigate(folderKey(action.id)))
            is BrowseAction.SetFilter -> _state.update { it.copy(filter = action.filter) }
            is BrowseAction.SetSort -> viewModelScope.launch { preferences.setDocumentsSort(action.by, action.direction) }
            is BrowseAction.SetLayout -> viewModelScope.launch { preferences.setDocumentsLayout(action.layout) }
            is BrowseAction.ToggleSelect -> toggleSelect(action.item)
            BrowseAction.SelectAll -> selectAll()
            BrowseAction.ClearSelection -> _state.update { it.copy(selection = emptySet()) }
            is BrowseAction.ShowDialog -> showDialog(action.dialog)
            BrowseAction.DismissDialog -> _state.update { it.copy(dialog = null, nameField = NameField()) }
            BrowseAction.UploadFiles -> startPick(photos = false)
            BrowseAction.UploadPhotos -> startPick(photos = true)
            BrowseAction.ScanDocument -> {
                _state.update { it.copy(dialog = null) }
                send(BrowseEffect.Navigate(ScanDocument(id.toKeyArg())))
            }
            is BrowseAction.NameChanged -> onNameChanged(action.text)
            BrowseAction.SubmitName -> submitName()
            is BrowseAction.StartMove -> startPicker(action.items, FolderPickerPurpose.Move)
            is BrowseAction.StartCopy -> startPicker(action.items, FolderPickerPurpose.Copy)
            is BrowseAction.ConfirmDelete -> confirmDelete(action.items)
            BrowseAction.Delete -> delete()
            BrowseAction.ViewUploads -> send(BrowseEffect.Navigate(Upload()))
            BrowseAction.DismissUploads -> uploads.dismissFinished()
            is BrowseAction.UndoDelete -> undo(action.items, action.firstName)
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferences.appPreferences.collect { prefs ->
                _state.update {
                    it.copy(sortBy = prefs.documentsSortBy, direction = prefs.documentsSortDirection, layout = prefs.documentsLayout)
                }
            }
        }
    }

    /** Sort, filter and retry restart the query. The old content stays until the new one arrives. */
    private fun observeContent() {
        val sort = _state.map { it.sortBy to it.direction }.distinctUntilChanged()
        val filter = _state.map { it.filter }.distinctUntilChanged()
        viewModelScope.launch {
            combine(sort, filter, retries) { s, f, _ -> Triple(s.first, s.second, f) }
                .flatMapLatest { (by, direction, filter) -> repository.folder(id, by, direction, filter) }
                .collect { loaded ->
                    _state.update { current ->
                        val keepOld = loaded is LoadState.Loading && current.content is LoadState.Content
                        val content = if (keepOld) current.content else loaded
                        // Drop selected items that no longer exist (deleted or moved elsewhere).
                        val live = (content as? LoadState.Content)?.value?.let { c -> current.selection.filter { c.nameOf(it) != null }.toSet() }
                        current.copy(content = content, selection = live ?: current.selection)
                    }
                }
        }
    }

    private fun observeUploads() {
        viewModelScope.launch {
            uploads.jobs.collect { jobs ->
                val uploading = jobs.count { it.state.isActive }
                val failed = jobs.count { it.state is JobState.Failed }
                _state.update { it.copy(uploads = if (uploading == 0 && failed == 0) null else UploadStatus(uploading, failed)) }
            }
        }
    }

    private fun observeRecent() {
        viewModelScope.launch {
            retries.flatMapLatest { repository.recentFiles(RECENT_LIMIT) }.collect { loaded ->
                _state.update { current ->
                    current.copy(recent = if (loaded is LoadState.Loading && current.recent is LoadState.Content) current.recent else loaded)
                }
            }
        }
    }

    private fun toggleSelect(item: ItemRef) = _state.update {
        it.copy(selection = if (item in it.selection) it.selection - item else it.selection + item)
    }

    private fun selectAll() = _state.update { s ->
        val c = s.loadedContent ?: return@update s
        s.copy(selection = (c.folders.map { it.ref() } + c.files.map { it.ref() }).toSet())
    }

    private fun showDialog(dialog: BrowseDialog) {
        val content = _state.value.loadedContent
        // Hidden in the UI as well; this keeps a stale tap from opening a sheet the user may not use.
        val allowed = when (dialog) {
            BrowseDialog.NewFolder, BrowseDialog.Add -> content?.folder?.permissions?.canEdit == true
            is BrowseDialog.Rename -> content?.let { ItemRights.of(it, listOf(dialog.item)).canEdit || dialog.item == id.asRef() } == true
            else -> true
        }
        if (!allowed) return
        val field = when {
            dialog !is BrowseDialog.Rename -> NameField()
            dialog.item is ItemRef.File -> NameField.forFile(dialog.originalName)
            else -> NameField(text = dialog.originalName)
        }
        _state.update { it.copy(dialog = dialog, nameField = field) }
    }

    private fun FolderId.asRef(): ItemRef = ItemRef.Folder(this)

    private fun startPick(photos: Boolean) {
        _state.update { it.copy(dialog = null) }
        send(BrowseEffect.PickSources(photos, id))
    }

    private fun onNameChanged(text: String) {
        val s = _state.value
        val except = (s.dialog as? BrowseDialog.Rename)?.item
        val siblings = s.loadedContent?.let { c -> if (except == id.asRef()) emptyList() else c.siblingNames(except) }.orEmpty()
        _state.update { it.copy(nameField = it.nameField.typed(text, siblings)) }
    }

    private fun submitName() {
        val s = _state.value
        val dialog = s.dialog
        if (s.nameField.submitting || (dialog != BrowseDialog.NewFolder && dialog !is BrowseDialog.Rename)) return
        onNameChanged(s.nameField.text)
        val field = _state.value.nameField
        if (field.error != null) return
        _state.update { it.copy(nameField = field.copy(submitting = true)) }
        viewModelScope.launch {
            val name = field.fullName
            val result = when (dialog) {
                is BrowseDialog.Rename -> repository.rename(dialog.item, name)
                else -> when (val created = repository.createFolder(id, name)) {
                    is DataResult.Success -> DataResult.Success(Unit)
                    is DataResult.Failure -> created
                }
            }
            when (result) {
                is DataResult.Success -> {
                    _state.update { it.copy(dialog = null, nameField = NameField()) }
                    val message = if (dialog is BrowseDialog.Rename) BrowseMessage.Renamed(name) else BrowseMessage.FolderCreated(name)
                    send(BrowseEffect.Message(message))
                }
                is DataResult.Failure -> {
                    val fieldError = (result.error as? DataError.Validation)?.fields?.get("name")
                    _state.update { it.copy(nameField = it.nameField.copy(submitting = false, serverError = fieldError)) }
                    if (fieldError == null) send(BrowseEffect.Message(BrowseMessage.Failed(result.error)))
                }
            }
        }
    }

    private fun startPicker(items: List<ItemRef>, purpose: FolderPickerPurpose) {
        if (items.isEmpty() || _state.value.busy) return
        val requestId = Uuid.random().toString()
        pendingPick = PendingPick(requestId, items, purpose)
        send(
            BrowseEffect.Navigate(
                FolderPicker(
                    requestId = requestId,
                    purpose = purpose,
                    excludeItemId = (items.firstOrNull { it is ItemRef.Folder } ?: items.first()).raw,
                ),
            ),
        )
    }

    private suspend fun onFolderPicked(picked: FolderPicked) {
        val pending = pendingPick?.takeIf { it.requestId == picked.requestId } ?: return
        pendingPick = null
        _state.update { it.copy(busy = true, selection = emptySet()) }
        val names = pending.items.mapNotNull { nameFor(it) }
        val outcome = transferItems(repository, pending.items, names, pending.purpose, picked.folderId.toFolderId())
        val first = names.firstOrNull().orEmpty()
        when (outcome) {
            is TransferOutcome.Refused -> send(BrowseEffect.Message(BrowseMessage.Refused(outcome.reason)))
            is TransferOutcome.Failed -> send(BrowseEffect.Message(BrowseMessage.Failed(outcome.error)))
            is TransferOutcome.Blocked -> _state.update { it.copy(dialog = BrowseDialog.MoveBlocked(outcome.names, outcome.destinationName)) }
            is TransferOutcome.Done -> {
                val moved = pending.purpose == FolderPickerPurpose.Move
                send(
                    BrowseEffect.Message(
                        if (moved) BrowseMessage.Moved(pending.items.size, first, outcome.destinationName) else BrowseMessage.Copied(pending.items.size, first, outcome.destinationName),
                    ),
                )
                // A folder moved from its own menu has left this place.
                if (moved && pending.items == listOf(id.asRef())) send(BrowseEffect.Close)
            }
        }
        _state.update { it.copy(busy = false) }
    }

    private fun nameFor(item: ItemRef): String? = _state.value.loadedContent?.let { c ->
        if (item == id.asRef()) c.folder.name else c.nameOf(item)
    }

    private fun confirmDelete(items: List<ItemRef>) {
        val content = _state.value.loadedContent ?: return
        val own = items == listOf(id.asRef())
        if (!own && !ItemRights.of(content, items).canDelete) return
        if (own && !content.folder.permissions.canDelete) return
        val first = nameFor(items.first()).orEmpty()
        _state.update { it.copy(dialog = BrowseDialog.Delete(items, items.size, first)) }
    }

    private fun delete() {
        val dialog = _state.value.dialog as? BrowseDialog.Delete ?: return
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, dialog = null, selection = emptySet()) }
        viewModelScope.launch {
            when (val result = repository.delete(dialog.items)) {
                is DataResult.Success -> {
                    val notice = DeleteNotice(dialog.items, dialog.count, dialog.firstName)
                    if (dialog.items == listOf(id.asRef())) {
                        deleteNotices.post(notice)
                        send(BrowseEffect.Close)
                    } else {
                        send(BrowseEffect.Message(BrowseMessage.Deleted(notice.count, notice.firstName, notice.items)))
                    }
                }
                is DataResult.Failure -> send(BrowseEffect.Message(BrowseMessage.Failed(result.error)))
            }
            _state.update { it.copy(busy = false) }
        }
    }

    private fun undo(items: List<ItemRef>, firstName: String) {
        viewModelScope.launch {
            val message = when (val result = repository.undoDelete(items)) {
                is DataResult.Success -> BrowseMessage.Restored(items.size, firstName)
                is DataResult.Failure -> BrowseMessage.Failed(result.error)
            }
            send(BrowseEffect.Message(message))
        }
    }

    private fun send(effect: BrowseEffect) {
        _effects.trySend(effect)
    }

    private companion object {
        const val RECENT_LIMIT = 8
    }
}
