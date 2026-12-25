package com.edmsplus.mobile.feature.messages.info

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_notice_added
import com.edmsplus.mobile.feature.messages.resources.msg_notice_muted
import com.edmsplus.mobile.feature.messages.resources.msg_notice_removed
import com.edmsplus.mobile.feature.messages.resources.msg_notice_renamed
import com.edmsplus.mobile.feature.messages.resources.msg_notice_unmuted
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ConversationInfoRoute(conversationId: String, navigator: AppNavigator) {
    val viewModel = koinViewModel<ConversationInfoViewModel>(key = "conversation-info-$conversationId") {
        parametersOf(ConversationId(conversationId))
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    CollectEffects(viewModel.effects) { effect ->
        val text = when (effect) {
            ConversationInfoEffect.Left -> {
                // Close this screen and the chat beneath it.
                navigator.back()
                navigator.back()
                return@CollectEffects
            }
            is ConversationInfoEffect.Notice -> getString(effect.notice.res())
            is ConversationInfoEffect.ShowError -> getString(effect.error.messageRes)
        }
        scope.launch { snackbars.showSnackbar(text) }
    }

    ConversationInfoScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = navigator::back,
        snackbarHostState = snackbars,
    )
}

private fun InfoNotice.res() = when (this) {
    InfoNotice.Muted -> Res.string.msg_notice_muted
    InfoNotice.Unmuted -> Res.string.msg_notice_unmuted
    InfoNotice.Renamed -> Res.string.msg_notice_renamed
    InfoNotice.MembersAdded -> Res.string.msg_notice_added
    InfoNotice.MemberRemoved -> Res.string.msg_notice_removed
}
