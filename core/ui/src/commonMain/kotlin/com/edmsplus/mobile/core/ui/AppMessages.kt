package com.edmsplus.mobile.core.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.core.domain.session.SessionOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest

/**
 * Confirmations that must outlive the screen that caused them, such as "Event saved" after the form closes.
 * The shell shows them above whatever screen comes next. A screen that stays open uses its own snackbar.
 *
 * A message is kept until it has been on screen for its full time. Changing workspace replaces every
 * screen, the one showing the message included, and the next one then shows it instead.
 */
class AppMessages : SessionBound {
    /** Compared by identity, so the same text twice is two messages. */
    private class Message(val text: String)

    private val waiting = MutableStateFlow<Message?>(null)

    fun show(text: String) {
        waiting.value = Message(text)
    }

    /** Hands each message to [display], which returns once it has been shown. A newer message cancels it. */
    internal suspend fun displayEach(display: suspend (String) -> Unit) {
        waiting.collectLatest { message ->
            if (message == null) return@collectLatest
            display(message.text)
            waiting.compareAndSet(message, null)
        }
    }

    /** Messages follow a person to another workspace, but never reach someone else. */
    override fun onOwnerChanged(from: SessionOwner?, to: SessionOwner?) {
        if (from != null && from.user != to?.user) waiting.value = null
    }
}

/** Shows [AppMessages]. Placed once, by the shell. A newer message replaces the one on screen. */
@Composable
fun AppMessageHost(messages: AppMessages, modifier: Modifier = Modifier) {
    val state = remember { SnackbarHostState() }
    LaunchedEffect(messages) { messages.displayEach { state.showSnackbar(it) } }
    EdmsSnackbarHost(state, modifier)
}
