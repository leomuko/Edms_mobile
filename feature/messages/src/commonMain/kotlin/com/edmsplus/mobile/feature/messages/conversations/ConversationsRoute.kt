package com.edmsplus.mobile.feature.messages.conversations

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.Chat
import com.edmsplus.mobile.core.navigation.NewGroup
import com.edmsplus.mobile.core.navigation.NewMessage
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ConversationsRoute(navigator: AppNavigator) {
    val viewModel = koinViewModel<ConversationsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConversationsScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = navigator::back,
        onOpen = { navigator.navigate(Chat(it.value)) },
        onNewMessage = { navigator.navigate(NewMessage) },
        onNewGroup = { navigator.navigate(NewGroup) },
    )
}
