package com.edmsplus.mobile.feature.workspacetools.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.domain.tools.AssistantLink
import com.edmsplus.mobile.core.domain.tools.AssistantMessage
import com.edmsplus.mobile.core.domain.tools.AssistantRepository
import com.edmsplus.mobile.core.navigation.EdmsKey
import com.edmsplus.mobile.core.ui.toNavKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssistantUiState(
    val messages: List<AssistantMessage> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val input: String = "",
    /** True from sending a question until its answer is complete or stopped. */
    val asking: Boolean = false,
    /** A sent question that has not reached the conversation yet. Shown as if it had. */
    val pending: String? = null,
    val confirmingClear: Boolean = false,
)

sealed interface AssistantAction {
    data class InputChanged(val value: String) : AssistantAction
    data object Send : AssistantAction
    data class Ask(val question: String) : AssistantAction
    data object Stop : AssistantAction
    data class OpenLink(val link: AssistantLink) : AssistantAction
    data object AskClear : AssistantAction
    data object ConfirmClear : AssistantAction
    data object CancelClear : AssistantAction
}

sealed interface AssistantEffect {
    data class Navigate(val key: EdmsKey) : AssistantEffect
    data class Failed(val error: DataError) : AssistantEffect
}

class AssistantViewModel(private val assistant: AssistantRepository) : ViewModel() {
    private val _state = MutableStateFlow(AssistantUiState(suggestions = assistant.suggestions))
    val state = _state.asStateFlow()
    private val _effects = Channel<AssistantEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()
    private var answering: Job? = null

    init {
        viewModelScope.launch {
            assistant.messages().collect { messages -> _state.update { it.copy(messages = messages, pending = null) } }
        }
    }

    fun onAction(action: AssistantAction) {
        when (action) {
            is AssistantAction.InputChanged -> _state.update { it.copy(input = action.value) }
            AssistantAction.Send -> ask(_state.value.input, fromInput = true)
            is AssistantAction.Ask -> ask(action.question, fromInput = false)
            AssistantAction.Stop -> answering?.cancel()
            is AssistantAction.OpenLink -> _effects.trySend(AssistantEffect.Navigate(action.link.target.toNavKey()))
            AssistantAction.AskClear ->
                if (_state.value.messages.isNotEmpty()) _state.update { it.copy(confirmingClear = true) }
            AssistantAction.CancelClear -> _state.update { it.copy(confirmingClear = false) }
            AssistantAction.ConfirmClear -> clear()
        }
    }

    private fun ask(question: String, fromInput: Boolean) {
        val text = question.trim()
        if (text.isEmpty() || _state.value.asking) return
        val before = _state.value.messages
        _state.update { it.copy(asking = true, pending = text, input = if (fromInput) "" else it.input) }
        answering = viewModelScope.launch {
            val result = assistant.ask(text)
            if (result is DataResult.Failure) {
                if (fromInput) giveBack(text)
                _effects.send(AssistantEffect.Failed(result.error))
            }
        }.also { job ->
            job.invokeOnCompletion { stopped ->
                // Stopped before the question reached the conversation, so it would be nowhere.
                if (stopped != null && fromInput && _state.value.messages == before) giveBack(text)
                _state.update { it.copy(asking = false, pending = null) }
            }
        }
    }

    /** Puts an unanswered question back so it can be sent again, unless something new is being typed. */
    private fun giveBack(question: String) = _state.update { it.copy(input = it.input.ifEmpty { question }) }

    private fun clear() {
        _state.update { it.copy(confirmingClear = false) }
        val running = answering
        viewModelScope.launch {
            // Stop first, or the stopped answer could reappear in the cleared conversation.
            running?.cancel()
            running?.join()
            assistant.clear()
        }
    }
}
