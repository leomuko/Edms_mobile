package com.edmsplus.mobile.feature.workspacetools.outofoffice

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.NewDelegation
import com.edmsplus.mobile.core.ui.AppMessages
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.workspacetools.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun OutOfOfficeRoute(navigator: AppNavigator) {
    val viewModel = koinViewModel<OutOfOfficeViewModel>()
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    CollectEffects(viewModel.effects) { effect ->
        scope.launch {
            snackbarHostState.showSnackbar(
                getString(
                    when (effect) {
                        OutOfOfficeEffect.Ended -> Res.string.tools_message_delegation_ended
                        is OutOfOfficeEffect.Failed -> effect.error.messageRes
                    },
                ),
            )
        }
    }
    OutOfOfficeScreen(
        state = state,
        onAction = viewModel::onAction,
        onNew = { navigator.navigate(NewDelegation) },
        onBack = navigator::back,
        snackbarHostState = snackbarHostState,
    )
}

@Composable
fun NewDelegationRoute(navigator: AppNavigator) {
    val viewModel = koinViewModel<NewDelegationViewModel>()
    val appMessages = koinInject<AppMessages>()
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            NewDelegationEffect.Close -> navigator.back()
            NewDelegationEffect.Created -> {
                appMessages.show(getString(Res.string.tools_message_delegation_created))
                navigator.back()
            }
            is NewDelegationEffect.Failed ->
                scope.launch { snackbarHostState.showSnackbar(getString(effect.error.messageRes)) }
        }
    }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.hasChanges,
        onBackCompleted = { viewModel.onAction(NewDelegationAction.Back) },
    )
    NewDelegationScreen(state, viewModel::onAction, snackbarHostState)
}
