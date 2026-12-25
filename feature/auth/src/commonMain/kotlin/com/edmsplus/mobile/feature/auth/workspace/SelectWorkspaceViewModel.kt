package com.edmsplus.mobile.feature.auth.workspace

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.session.WorkspaceRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Choosing an organization after sign-in, or switching from More. After sign-in the shell changes graph
 * when the session becomes active, so this screen does not navigate; when switching it closes itself.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SelectWorkspaceViewModel(
    private val fromSettings: Boolean,
    private val session: SessionRepository,
    private val workspaces: WorkspaceRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SelectWorkspaceUiState(fromSettings = fromSettings))
    val state: StateFlow<SelectWorkspaceUiState> = _state.asStateFlow()

    private val _effects = Channel<SelectWorkspaceEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val organizationsKey = MutableStateFlow(0)
    private val invitationsKey = MutableStateFlow(0)
    private val requestsKey = MutableStateFlow(0)

    init {
        observe(organizationsKey, workspaces::workspaces) { s, v -> s.copy(organizations = v) }
        observe(invitationsKey, workspaces::invitations) { s, v -> s.copy(invitations = v) }
        observe(requestsKey, workspaces::joinRequests) { s, v -> s.copy(requests = v) }
        session.session.onEach { current ->
            val id = (current as? Session.Active)?.workspace?.id
            _state.update { it.copy(currentWorkspaceId = id) }
        }.launchIn(viewModelScope)
    }

    fun onAction(action: SelectWorkspaceAction) {
        when (action) {
            is SelectWorkspaceAction.SelectTab -> _state.update { it.copy(tab = action.tab) }
            is SelectWorkspaceAction.Select -> select(action.workspace)
            SelectWorkspaceAction.RetryOrganizations -> organizationsKey.update { it + 1 }
            SelectWorkspaceAction.RetryInvitations -> invitationsKey.update { it + 1 }
            SelectWorkspaceAction.RetryRequests -> requestsKey.update { it + 1 }
            SelectWorkspaceAction.OpenCreateSheet -> _state.update { it.copy(createSheet = CreateOrganizationState()) }
            SelectWorkspaceAction.DismissCreateSheet -> _state.update { it.copy(createSheet = null) }
            is SelectWorkspaceAction.CreateNameChanged -> _state.update {
                it.copy(createSheet = it.createSheet?.copy(name = action.value, error = null))
            }
            SelectWorkspaceAction.CreateOrganization -> createOrganization()
            is SelectWorkspaceAction.Accept -> accept(action)
            is SelectWorkspaceAction.AskDecline -> _state.update { it.copy(declining = action.invitation) }
            SelectWorkspaceAction.DismissDecline -> _state.update { it.copy(declining = null) }
            SelectWorkspaceAction.ConfirmDecline -> decline()
            is SelectWorkspaceAction.CancelRequest -> cancelRequest(action)
            is SelectWorkspaceAction.JoinIdChanged -> _state.update {
                it.copy(join = it.join.copy(organizationId = action.value.filter(Char::isDigit).take(MAX_ID_DIGITS), error = null))
            }
            is SelectWorkspaceAction.JoinMessageChanged -> _state.update { it.copy(join = it.join.copy(message = action.value)) }
            SelectWorkspaceAction.SendJoinRequest -> sendJoinRequest()
            SelectWorkspaceAction.SignOut -> signOut()
            SelectWorkspaceAction.Back -> _effects.trySend(SelectWorkspaceEffect.Close)
        }
    }

    private fun <T> observe(
        key: StateFlow<Int>,
        source: () -> Flow<LoadState<T>>,
        apply: (SelectWorkspaceUiState, LoadState<T>) -> SelectWorkspaceUiState,
    ) {
        key.flatMapLatest { source() }
            .onEach { loaded -> _state.update { apply(it, loaded) } }
            .launchIn(viewModelScope)
    }

    private fun select(workspace: Workspace) {
        val current = _state.value
        if (current.selectingId != null || current.signingOut) return
        if (fromSettings && workspace.id == current.currentWorkspaceId) {
            _effects.trySend(SelectWorkspaceEffect.Close)
            return
        }
        _state.update { it.copy(selectingId = workspace.id) }
        viewModelScope.launch {
            val result = if (fromSettings) session.switchWorkspace(workspace.id) else session.selectWorkspace(workspace.id)
            _state.update { it.copy(selectingId = null) }
            when (result) {
                is DataResult.Success -> if (fromSettings) _effects.send(SelectWorkspaceEffect.Close)
                is DataResult.Failure -> fail(result.error)
            }
        }
    }

    private fun createOrganization() {
        val sheet = _state.value.createSheet ?: return
        if (sheet.submitting) return
        val name = sheet.name.trim()
        val error = when {
            name.isEmpty() -> NameError.Required
            name.length < MIN_NAME -> NameError.TooShort
            name.length > MAX_NAME -> NameError.TooLong
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(createSheet = sheet.copy(error = error)) }
            return
        }
        _state.update { it.copy(createSheet = sheet.copy(submitting = true)) }
        viewModelScope.launch {
            when (val result = workspaces.createOrganization(name)) {
                is DataResult.Success -> {
                    _state.update { it.copy(createSheet = null, tab = WorkspaceTab.Organizations) }
                    _effects.send(SelectWorkspaceEffect.Show(WorkspaceMessage.Created(result.value.name)))
                }
                is DataResult.Failure -> _state.update {
                    it.copy(createSheet = sheet.copy(submitting = false, error = result.error.toNameError()))
                }
            }
        }
    }

    private fun DataError.toNameError(): NameError? = if (this is DataError.Validation) NameError.TooShort else null

    private fun accept(action: SelectWorkspaceAction.Accept) {
        if (_state.value.busyInvitationId != null) return
        _state.update { it.copy(busyInvitationId = action.invitation.id) }
        viewModelScope.launch {
            val result = workspaces.acceptInvitation(action.invitation.id)
            _state.update { it.copy(busyInvitationId = null) }
            when (result) {
                is DataResult.Success -> {
                    _state.update { it.copy(tab = WorkspaceTab.Organizations) }
                    _effects.send(SelectWorkspaceEffect.Show(WorkspaceMessage.Joined(action.invitation.workspaceName)))
                }
                is DataResult.Failure -> fail(result.error)
            }
        }
    }

    private fun decline() {
        val invitation = _state.value.declining ?: return
        _state.update { it.copy(declining = null, busyInvitationId = invitation.id) }
        viewModelScope.launch {
            val result = workspaces.declineInvitation(invitation.id)
            _state.update { it.copy(busyInvitationId = null) }
            when (result) {
                is DataResult.Success -> _effects.send(SelectWorkspaceEffect.Show(WorkspaceMessage.Declined(invitation.workspaceName)))
                is DataResult.Failure -> fail(result.error)
            }
        }
    }

    private fun cancelRequest(action: SelectWorkspaceAction.CancelRequest) {
        if (_state.value.busyRequestId != null) return
        _state.update { it.copy(busyRequestId = action.request.id) }
        viewModelScope.launch {
            val result = workspaces.cancelRequest(action.request.id)
            _state.update { it.copy(busyRequestId = null) }
            when (result) {
                is DataResult.Success -> _effects.send(SelectWorkspaceEffect.Show(WorkspaceMessage.RequestCancelled))
                is DataResult.Failure -> fail(result.error)
            }
        }
    }

    private fun sendJoinRequest() {
        val join = _state.value.join
        if (join.submitting) return
        val id = join.organizationId.toLongOrNull()
        if (id == null) {
            _state.update { it.copy(join = join.copy(error = JoinError.IdRequired)) }
            return
        }
        _state.update { it.copy(join = join.copy(submitting = true, error = null)) }
        viewModelScope.launch {
            when (val result = workspaces.requestToJoin(WorkspaceId(id), join.message.trim())) {
                is DataResult.Success -> {
                    _state.update { it.copy(join = JoinState(), tab = WorkspaceTab.MyRequests) }
                    _effects.send(SelectWorkspaceEffect.Show(WorkspaceMessage.RequestSent))
                }
                is DataResult.Failure -> _state.update {
                    it.copy(join = join.copy(submitting = false, error = result.error.toJoinError(isMember = it.isMemberOf(id))))
                }
            }
        }
    }

    private fun SelectWorkspaceUiState.isMemberOf(id: Long): Boolean =
        (organizations as? LoadState.Content)?.value.orEmpty().any { it.id.value == id }

    private fun DataError.toJoinError(isMember: Boolean): JoinError = when (this) {
        DataError.NotFound -> JoinError.NotFound
        DataError.Conflict -> if (isMember) JoinError.AlreadyMember else JoinError.AlreadyRequested
        is DataError.Validation -> JoinError.IdRequired
        else -> JoinError.Generic
    }

    private fun signOut() {
        if (_state.value.signingOut) return
        _state.update { it.copy(signingOut = true) }
        viewModelScope.launch {
            session.signOut()
            _state.update { it.copy(signingOut = false) }
        }
    }

    private suspend fun fail(error: DataError) {
        _effects.send(SelectWorkspaceEffect.Show(WorkspaceMessage.Failed(error)))
    }

    private companion object {
        const val MAX_ID_DIGITS = 12
        const val MIN_NAME = 2
        const val MAX_NAME = 80
    }
}
