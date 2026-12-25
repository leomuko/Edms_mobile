package com.edmsplus.mobile.feature.workspacetools.assistant

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AssistantRoute(navigator: AppNavigator) {
    val viewModel = koinViewModel<AssistantViewModel>()
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is AssistantEffect.Navigate -> navigator.navigate(effect.key)
            is AssistantEffect.Failed ->
                scope.launch { snackbarHostState.showSnackbar(getString(effect.error.messageRes)) }
        }
    }
    AssistantScreen(state, viewModel::onAction, navigator::back, snackbarHostState)
}
