package com.edmsplus.mobile.feature.auth.workspace

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_msg_created
import com.edmsplus.mobile.feature.auth.resources.auth_msg_declined
import com.edmsplus.mobile.feature.auth.resources.auth_msg_joined
import com.edmsplus.mobile.feature.auth.resources.auth_msg_request_cancelled
import com.edmsplus.mobile.feature.auth.resources.auth_msg_request_sent
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun SelectWorkspaceRoute(
    fromSettings: Boolean,
    navigator: AppNavigator,
    viewModel: SelectWorkspaceViewModel = koinViewModel(parameters = { parametersOf(fromSettings) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            SelectWorkspaceEffect.Close -> navigator.back()
            is SelectWorkspaceEffect.Show -> scope.launch { snackbar.showSnackbar(effect.message.text()) }
        }
    }
    SelectWorkspaceScreen(state, snackbar, viewModel::onAction)
}

private suspend fun WorkspaceMessage.text(): String = when (this) {
    is WorkspaceMessage.Joined -> getString(Res.string.auth_msg_joined, name)
    is WorkspaceMessage.Declined -> getString(Res.string.auth_msg_declined, name)
    is WorkspaceMessage.Created -> getString(Res.string.auth_msg_created, name)
    WorkspaceMessage.RequestSent -> getString(Res.string.auth_msg_request_sent)
    WorkspaceMessage.RequestCancelled -> getString(Res.string.auth_msg_request_cancelled)
    is WorkspaceMessage.Failed -> getString(error.messageRes)
}
