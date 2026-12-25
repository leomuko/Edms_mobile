package com.edmsplus.mobile.feature.documents.picker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.DestinationCheck
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.FolderContent
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.navigation.FolderPicked
import com.edmsplus.mobile.core.navigation.FolderPickerPurpose
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.feature.documents.browse.NameField
import com.edmsplus.mobile.feature.documents.support.siblingNames
import com.edmsplus.mobile.feature.documents.support.toFolderId
import com.edmsplus.mobile.feature.documents.support.toKeyArg
import com.edmsplus.mobile.feature.documents.support.validateName
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PickerUiState(
    val purpose: FolderPickerPurpose,
    val current: FolderId = FolderId.Root,
    val content: LoadState<FolderContent> = LoadState.Loading,
    /** Null while the answer for [current] is still being fetched. */
    val check: DestinationCheck? = null,
    val newFolderOpen: Boolean = false,
    val nameField: NameField = NameField(),
)

sealed interface PickerAction {
    data object Retry : PickerAction
    data class Open(val id: FolderId) : PickerAction
    /** Back arrow: up one level, and out of the picker from the top. */
    data object Up : PickerAction
    data object Choose : PickerAction
    data object OpenNewFolder : PickerAction
    data object DismissNewFolder : PickerAction
    data class NameChanged(val text: String) : PickerAction
    data object CreateFolder : PickerAction
}

sealed interface PickerEffect {
    data object Close : PickerEffect
    data class Failed(val error: DataError) : PickerEffect
}

/**
 * What the picker was opened with, passed to Koin as one parameter: Koin matches separate parameters by
 * type, so a null folder id would be filled with the request id.
 */
data class FolderPickerArgs(
    val requestId: String,
    val purpose: FolderPickerPurpose,
    val startFolderId: String?,
    val excludeItemId: String?,
)

/**
 * Browses folders and answers through [NavResults] with the caller's [requestId]. The destination is
 * checked for every folder shown, so "Move here" is off with a reason where the move would not be allowed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FolderPickerViewModel(
    args: FolderPickerArgs,
    private val repository: DocumentsRepository,
    private val results: NavResults,
) : ViewModel() {
    private val requestId = args.requestId
    private val excludeItemId = args.excludeItemId
    private val _state = MutableStateFlow(PickerUiState(args.purpose, current = args.startFolderId.toFolderId()))
    val state: StateFlow<PickerUiState> = _state.asStateFlow()
    private val _effects = Channel<PickerEffect>(Channel.BUFFERED)
    val effects: Flow<PickerEffect> = _effects.receiveAsFlow()

    private val current = MutableStateFlow(args.startFolderId.toFolderId())
    private val retries = MutableStateFlow(0)
    private val excluded = viewModelScope.async { resolveExcluded() }

    init {
        viewModelScope.launch {
            combine(current, retries) { id, _ -> id }
                .flatMapLatest { id -> repository.folder(id) }
                .collect { loaded ->
                    _state.update { s ->
                        val keep = loaded is LoadState.Loading && s.content is LoadState.Content
                        s.copy(content = if (keep) s.content else loaded)
                    }
                }
        }
        viewModelScope.launch {
            current.collect { id ->
                _state.update { it.copy(current = id, check = null) }
                val check = repository.checkDestination(listOfNotNull(excluded.await()), id)
                _state.update { if (it.current == id) it.copy(check = check) else it }
            }
        }
    }

    fun onAction(action: PickerAction) {
        when (action) {
            PickerAction.Retry -> retries.update { it + 1 }
            is PickerAction.Open -> current.value = action.id
            PickerAction.Up -> up()
            PickerAction.Choose -> choose()
            PickerAction.OpenNewFolder -> _state.update { it.copy(newFolderOpen = true, nameField = NameField()) }
            PickerAction.DismissNewFolder -> _state.update { it.copy(newFolderOpen = false, nameField = NameField()) }
            is PickerAction.NameChanged -> onNameChanged(action.text)
            PickerAction.CreateFolder -> createFolder()
        }
    }

    private fun up() {
        val content = _state.value.content as? LoadState.Content
        val parent = content?.value?.folder?.parentId
        if (_state.value.current == FolderId.Root || parent == null) _effects.trySend(PickerEffect.Close) else current.value = parent
    }

    private fun choose() {
        val s = _state.value
        if (s.check != DestinationCheck.Allowed) return
        results.send(FolderPicked(requestId, s.current.toKeyArg()))
        _effects.trySend(PickerEffect.Close)
    }

    private fun onNameChanged(text: String) {
        val siblings = (_state.value.content as? LoadState.Content)?.value?.siblingNames().orEmpty()
        _state.update { it.copy(nameField = NameField(text = text, error = validateName(text, siblings))) }
    }

    private fun createFolder() {
        val s = _state.value
        if (s.nameField.submitting) return
        onNameChanged(s.nameField.text)
        val field = _state.value.nameField
        if (field.error != null) return
        _state.update { it.copy(nameField = field.copy(submitting = true)) }
        viewModelScope.launch {
            when (val result = repository.createFolder(s.current, field.text.trim())) {
                is DataResult.Success -> _state.update { it.copy(newFolderOpen = false, nameField = NameField()) }
                is DataResult.Failure -> {
                    val message = (result.error as? DataError.Validation)?.fields?.get("name")
                    _state.update { it.copy(nameField = it.nameField.copy(submitting = false, serverError = message)) }
                    if (message == null) _effects.trySend(PickerEffect.Failed(result.error))
                }
            }
        }
    }

    /** The caller names one item by id; a folder id answers as a folder, anything else is a file. */
    private suspend fun resolveExcluded(): ItemRef? {
        val raw = excludeItemId ?: return null
        val asFolder = repository.folder(FolderId(raw)).first { it !is LoadState.Loading }
        return if (asFolder is LoadState.Content) ItemRef.Folder(FolderId(raw)) else ItemRef.File(FileId(raw))
    }
}
