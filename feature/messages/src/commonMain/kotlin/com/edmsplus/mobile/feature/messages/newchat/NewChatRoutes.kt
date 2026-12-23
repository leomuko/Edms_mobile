package com.edmsplus.mobile.feature.messages.newchat

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.Chat
import com.edmsplus.mobile.core.navigation.NewGroup
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun NewMessageRoute(navigator: AppNavigator) {
    val viewModel = koinViewModel<NewMessageViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    NewChatEffects(viewModel.effects, navigator, snackbars)
    NewMessageScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = navigator::back,
        onNewGroup = { navigator.navigate(NewGroup) },
        snackbarHostState = snackbars,
    )
}

@Composable
fun NewGroupRoute(navigator: AppNavigator) {
    val viewModel = koinViewModel<NewGroupViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    NewChatEffects(viewModel.effects, navigator, snackbars)
    NewGroupScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = navigator::back,
        snackbarHostState = snackbars,
    )
}

@Composable
private fun NewChatEffects(effects: Flow<NewChatEffect>, navigator: AppNavigator, snackbars: SnackbarHostState) {
    val scope = rememberCoroutineScope()
    CollectEffects(effects) { effect ->
        when (effect) {
            is NewChatEffect.OpenChat -> {
                // The picker is done with, so back from the chat returns to where the user came from.
                navigator.back()
                navigator.navigate(Chat(effect.id.value))
            }
            is NewChatEffect.ShowError -> {
                val text = getString(effect.error.messageRes)
                scope.launch { snackbars.showSnackbar(text) }
            }
        }
    }
}
