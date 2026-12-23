package com.edmsplus.mobile.feature.messages.newchat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.messages.ConversationRepository
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.session.SessionRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NewGroupViewModel(
    private val conversations: ConversationRepository,
    directory: DirectoryRepository,
    session: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(NewGroupUiState())
    val state: StateFlow<NewGroupUiState> = _state.asStateFlow()

    private val _effects = Channel<NewChatEffect>(Channel.BUFFERED)
    val effects: Flow<NewChatEffect> = _effects.receiveAsFlow()

    private val retries = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            colleagues(_state.map { it.query }, retries, directory, session).collect { result ->
                _state.update { it.copy(people = it.people.followedBy(result)) }
            }
        }
    }

    fun onAction(action: NewGroupAction) {
        when (action) {
            is NewGroupAction.NameChanged -> _state.update { it.copy(name = action.name) }
            is NewGroupAction.QueryChanged -> _state.update { it.copy(query = action.query) }
            is NewGroupAction.Toggle -> _state.update {
                val selected = if (action.userNo in it.selected) it.selected - action.userNo else it.selected + action.userNo
                it.copy(selected = selected)
            }
            NewGroupAction.Create -> create()
            NewGroupAction.Retry -> {
                _state.update { it.copy(people = LoadState.Loading) }
                retries.update { it + 1 }
            }
        }
    }

    private fun create() {
        if (_state.value.submitting) return
        _state.update { it.copy(attempted = true) }
        val form = _state.value
        if (form.nameError != null || form.membersError != null) return
        _state.update { it.copy(submitting = true) }
        viewModelScope.launch {
            val result = conversations.createGroup(form.name.trim(), form.selected.toList())
            when (result) {
                is DataResult.Success -> _effects.send(NewChatEffect.OpenChat(result.value.id))
                is DataResult.Failure -> {
                    _state.update { it.copy(submitting = false) }
                    _effects.send(NewChatEffect.ShowError(result.error))
                }
            }
        }
    }
}
