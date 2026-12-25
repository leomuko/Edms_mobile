package com.edmsplus.mobile.feature.messages.chat

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.ConversationInfo
import com.edmsplus.mobile.core.navigation.Preview
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_notice_deleted
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ChatRoute(conversationId: String, navigator: AppNavigator) {
    val viewModel = koinViewModel<ChatViewModel>(key = "chat-$conversationId") {
        parametersOf(ConversationId(conversationId))
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            ChatEffect.ScrollToLatest -> scope.launch { listState.scrollToItem(0) }
            ChatEffect.MessageDeleted -> {
                val text = getString(Res.string.msg_notice_deleted)
                scope.launch { snackbars.showSnackbar(text) }
            }
            is ChatEffect.ShowError -> {
                val text = getString(effect.error.messageRes)
                scope.launch { snackbars.showSnackbar(text) }
            }
        }
    }

    LifecycleStartEffect(viewModel) {
        viewModel.onAction(ChatAction.OnScreenChanged(true))
        onStopOrDispose { viewModel.onAction(ChatAction.OnScreenChanged(false)) }
    }

    ChatScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = navigator::back,
        onOpenInfo = { navigator.navigate(ConversationInfo(conversationId)) },
        onOpenFile = { navigator.navigate(Preview(it.value)) },
        listState = listState,
        snackbarHostState = snackbars,
    )
}
