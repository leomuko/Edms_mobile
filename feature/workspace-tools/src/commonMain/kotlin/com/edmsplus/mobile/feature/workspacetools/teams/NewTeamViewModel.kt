package com.edmsplus.mobile.feature.workspacetools.teams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.map
import com.edmsplus.mobile.core.common.updatedWith
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.tools.TeamRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewTeamUiState(
    val name: String = "",
    val description: String = "",
    val members: Set<UserNo> = emptySet(),
    /** Everyone but the user, who joins as owner anyway. */
    val people: LoadState<List<Person>> = LoadState.Loading,
    val nameMissing: Boolean = false,
    val saving: Boolean = false,
    val picking: Boolean = false,
    val confirmingDiscard: Boolean = false,
) {
    val hasChanges: Boolean get() = name.isNotBlank() || description.isNotBlank() || members.isNotEmpty()
}

sealed interface NewTeamAction {
    data class NameChanged(val value: String) : NewTeamAction
    data class DescriptionChanged(val value: String) : NewTeamAction
    data class MembersChanged(val members: Set<UserNo>) : NewTeamAction
    data class PickMembers(val show: Boolean) : NewTeamAction
    data object RetryPeople : NewTeamAction
    data object Create : NewTeamAction
    data object Back : NewTeamAction
    data object ConfirmDiscard : NewTeamAction
    data object KeepEditing : NewTeamAction
}

sealed interface NewTeamEffect {
    /** Left without creating. */
    data object Close : NewTeamEffect
    data object Created : NewTeamEffect
    data class Failed(val error: DataError) : NewTeamEffect
}

class NewTeamViewModel(
    private val teams: TeamRepository,
    private val directory: DirectoryRepository,
    session: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(NewTeamUiState())
    val state = _state.asStateFlow()
    private val _effects = Channel<NewTeamEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val me = (session.session.value as? Session.Active)?.user?.userNo
    private var loadingPeople: Job? = null

    init {
        loadPeople()
    }

    fun onAction(action: NewTeamAction) {
        when (action) {
            is NewTeamAction.NameChanged ->
                _state.update { it.copy(name = action.value, nameMissing = it.nameMissing && action.value.isBlank()) }
            is NewTeamAction.DescriptionChanged -> _state.update { it.copy(description = action.value) }
            is NewTeamAction.MembersChanged -> _state.update { it.copy(members = action.members) }
            is NewTeamAction.PickMembers -> _state.update { it.copy(picking = action.show) }
            NewTeamAction.RetryPeople -> loadPeople()
            NewTeamAction.Create -> create()
            NewTeamAction.Back -> when {
                _state.value.saving -> Unit
                _state.value.hasChanges -> _state.update { it.copy(confirmingDiscard = true) }
                else -> _effects.trySend(NewTeamEffect.Close)
            }
            NewTeamAction.ConfirmDiscard -> {
                _state.update { it.copy(confirmingDiscard = false) }
                _effects.trySend(NewTeamEffect.Close)
            }
            NewTeamAction.KeepEditing -> _state.update { it.copy(confirmingDiscard = false) }
        }
    }

    private fun loadPeople() {
        loadingPeople?.cancel()
        _state.update { it.copy(people = LoadState.Loading) }
        loadingPeople = viewModelScope.launch {
            directory.people().collect { result -> _state.update { it.copy(people = it.people.updatedWith(result.map { all -> all.filter { p -> p.userNo != me } })) } }
        }
    }

    private fun create() {
        val current = _state.value
        if (current.saving) return
        if (current.name.isBlank()) {
            _state.update { it.copy(nameMissing = true) }
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val result = teams.create(current.name.trim(), current.description.trim(), current.members.toList())
            when (result) {
                is DataResult.Success -> _effects.send(NewTeamEffect.Created)
                is DataResult.Failure -> {
                    val error = result.error
                    if (error is DataError.Validation && "name" in error.fields) {
                        _state.update { it.copy(saving = false, nameMissing = true) }
                    } else {
                        _state.update { it.copy(saving = false) }
                        _effects.send(NewTeamEffect.Failed(error))
                    }
                }
            }
        }
    }
}
