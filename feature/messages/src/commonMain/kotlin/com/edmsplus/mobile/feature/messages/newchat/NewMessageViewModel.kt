package com.edmsplus.mobile.feature.messages.newchat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.UserNo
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

class NewMessageViewModel(
    private val conversations: ConversationRepository,
    directory: DirectoryRepository,
    session: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(NewMessageUiState())
    val state: StateFlow<NewMessageUiState> = _state.asStateFlow()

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

    fun onAction(action: NewMessageAction) {
        when (action) {
            is NewMessageAction.QueryChanged -> _state.update { it.copy(query = action.query) }
            is NewMessageAction.Pick -> open(action.userNo)
            NewMessageAction.Retry -> {
                _state.update { it.copy(people = LoadState.Loading) }
                retries.update { it + 1 }
            }
        }
    }

    private fun open(userNo: UserNo) {
        if (_state.value.opening != null) return
        _state.update { it.copy(opening = userNo) }
        viewModelScope.launch {
            val result = conversations.startDirect(userNo)
            when (result) {
                is DataResult.Success -> _effects.send(NewChatEffect.OpenChat(result.value.id))
                is DataResult.Failure -> {
                    _state.update { it.copy(opening = null) }
                    _effects.send(NewChatEffect.ShowError(result.error))
                }
            }
        }
    }
}
