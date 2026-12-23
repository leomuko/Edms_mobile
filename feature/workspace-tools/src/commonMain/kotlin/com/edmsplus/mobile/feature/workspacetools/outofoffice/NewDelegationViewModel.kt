package com.edmsplus.mobile.feature.workspacetools.outofoffice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.updatedWith
import com.edmsplus.mobile.core.domain.RoleNo
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.people.Role
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.tools.DelegateChoice
import com.edmsplus.mobile.core.domain.tools.Delegation
import com.edmsplus.mobile.core.domain.tools.DelegationDraft
import com.edmsplus.mobile.core.domain.tools.DelegationRepository
import com.edmsplus.mobile.core.domain.tools.WorkType
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DelegateKind { Colleague, Role }

data class NewDelegationUiState(
    val kind: DelegateKind = DelegateKind.Colleague,
    val person: UserNo? = null,
    val role: RoleNo? = null,
    val coverage: Set<WorkType> = WorkType.entries.toSet(),
    val from: Instant? = null,
    val until: Instant? = null,
    val note: String = "",
    val me: UserNo? = null,
    val people: LoadState<List<Person>> = LoadState.Loading,
    val roles: LoadState<List<Role>> = LoadState.Loading,
    /** Active and upcoming delegations, read when creating so overlaps can be refused. */
    val existing: List<Delegation> = emptyList(),
    val errors: DelegationErrors = DelegationErrors(),
    val showErrors: Boolean = false,
    val saving: Boolean = false,
    val picking: Boolean = false,
    val confirmingDiscard: Boolean = false,
    /** True once the user has changed anything, so leaving asks first. */
    val hasChanges: Boolean = false,
) {
    val draft: DelegationDraft
        get() = DelegationDraft(
            delegate = when (kind) {
                DelegateKind.Colleague -> person?.let { DelegateChoice.User(it) }
                DelegateKind.Role -> role?.let { DelegateChoice.ByRole(it) }
            },
            coverage = coverage,
            validFrom = from,
            validUntil = until,
            note = note.trim(),
        )
}

sealed interface NewDelegationAction {
    data class KindChanged(val kind: DelegateKind) : NewDelegationAction
    data class PersonPicked(val userNo: UserNo?) : NewDelegationAction
    data class RolePicked(val roleNo: RoleNo) : NewDelegationAction
    data class ToggleCoverage(val type: WorkType) : NewDelegationAction
    data class FromChanged(val value: Instant?) : NewDelegationAction
    data class UntilChanged(val value: Instant?) : NewDelegationAction
    data class NoteChanged(val value: String) : NewDelegationAction
    data class PickPerson(val show: Boolean) : NewDelegationAction
    data object RetryPeople : NewDelegationAction
    data object RetryRoles : NewDelegationAction
    data object Create : NewDelegationAction
    data object Back : NewDelegationAction
    data object ConfirmDiscard : NewDelegationAction
    data object KeepEditing : NewDelegationAction
}

sealed interface NewDelegationEffect {
    /** Left without creating. */
    data object Close : NewDelegationEffect
    data object Created : NewDelegationEffect
    data class Failed(val error: DataError) : NewDelegationEffect
}

class NewDelegationViewModel(
    private val repository: DelegationRepository,
    private val directory: DirectoryRepository,
    session: SessionRepository,
    private val clock: Clock = Clock.System,
) : ViewModel() {
    private val _state = MutableStateFlow(
        NewDelegationUiState(from = clock.now(), me = (session.session.value as? Session.Active)?.user?.userNo),
    )
    val state = _state.asStateFlow()
    private val _effects = Channel<NewDelegationEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var loadingPeople: Job? = null
    private var loadingRoles: Job? = null

    init {
        loadPeople()
        loadRoles()
    }

    fun onAction(action: NewDelegationAction) {
        when (action) {
            is NewDelegationAction.KindChanged -> edit { it.copy(kind = action.kind) }
            is NewDelegationAction.PersonPicked -> edit { it.copy(person = action.userNo, picking = false) }
            is NewDelegationAction.RolePicked -> edit { it.copy(role = action.roleNo) }
            is NewDelegationAction.ToggleCoverage ->
                edit { it.copy(coverage = DelegationRules.toggle(it.coverage, action.type)) }
            is NewDelegationAction.FromChanged -> edit { it.copy(from = action.value) }
            is NewDelegationAction.UntilChanged -> edit { it.copy(until = action.value) }
            is NewDelegationAction.NoteChanged -> edit { it.copy(note = action.value) }
            is NewDelegationAction.PickPerson -> _state.update { it.copy(picking = action.show) }
            NewDelegationAction.RetryPeople -> loadPeople()
            NewDelegationAction.RetryRoles -> loadRoles()
            NewDelegationAction.Create -> create()
            NewDelegationAction.Back -> when {
                _state.value.saving -> Unit
                _state.value.hasChanges -> _state.update { it.copy(confirmingDiscard = true) }
                else -> _effects.trySend(NewDelegationEffect.Close)
            }
            NewDelegationAction.ConfirmDiscard -> {
                _state.update { it.copy(confirmingDiscard = false) }
                _effects.trySend(NewDelegationEffect.Close)
            }
            NewDelegationAction.KeepEditing -> _state.update { it.copy(confirmingDiscard = false) }
        }
    }

    private fun loadPeople() {
        loadingPeople?.cancel()
        _state.update { it.copy(people = LoadState.Loading) }
        loadingPeople = viewModelScope.launch {
            directory.people().collect { result -> _state.update { it.copy(people = it.people.updatedWith(result)) } }
        }
    }

    private fun loadRoles() {
        loadingRoles?.cancel()
        _state.update { it.copy(roles = LoadState.Loading) }
        loadingRoles = viewModelScope.launch {
            directory.roles().collect { result -> _state.update { it.copy(roles = it.roles.updatedWith(result)) } }
        }
    }

    private fun edit(change: (NewDelegationUiState) -> NewDelegationUiState) = _state.update {
        val next = change(it).copy(hasChanges = true)
        if (next.showErrors) next.copy(errors = validate(next)) else next
    }

    private fun validate(state: NewDelegationUiState) = DelegationRules.validate(state.draft, clock.now(), state.me, state.existing)

    private fun create() {
        val current = _state.value
        if (current.saving) return
        val errors = validate(current)
        if (errors.any) {
            _state.update { it.copy(errors = errors, showErrors = true) }
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch { send(current.draft) }
    }

    private suspend fun send(draft: DelegationDraft) {
        when (val list = repository.delegations().first { it !is LoadState.Loading }) {
            is LoadState.Content -> _state.update { it.copy(existing = list.value.active + list.value.upcoming) }
            is LoadState.Failed -> return fail(list.error)
            LoadState.Loading -> return
        }
        val errors = validate(_state.value.copy(from = draft.validFrom, until = draft.validUntil))
        if (errors.overlaps != null) {
            _state.update { it.copy(errors = errors, showErrors = true, saving = false) }
            return
        }
        when (val result = repository.create(draft)) {
            is DataResult.Success -> _effects.send(NewDelegationEffect.Created)
            is DataResult.Failure -> fail(result.error)
        }
    }

    private suspend fun fail(error: DataError) {
        _state.update { it.copy(saving = false) }
        _effects.send(NewDelegationEffect.Failed(error))
    }
}
