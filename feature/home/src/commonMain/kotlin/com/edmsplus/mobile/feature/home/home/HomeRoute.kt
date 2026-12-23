package com.edmsplus.mobile.feature.home.home

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.home.common.EveryMinuteWhileVisible
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_task_completed
import com.edmsplus.mobile.feature.home.resources.home_task_reopened
import com.edmsplus.mobile.feature.home.resources.home_undo
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun HomeRoute(navigator: AppNavigator, viewModel: HomeViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    EveryMinuteWhileVisible { viewModel.onAction(HomeAction.Resumed) }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is HomeEffect.Open -> navigator.navigate(effect.key)
            is HomeEffect.OpenInTab -> navigator.openInTab(effect.tab, effect.key)
            is HomeEffect.TaskCompleted -> scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                val result = snackbar.showSnackbar(
                    message = getString(Res.string.home_task_completed),
                    actionLabel = getString(Res.string.home_undo),
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.onAction(HomeAction.UndoComplete(effect.taskId))
            }
            HomeEffect.TaskReopened -> scope.launch { snackbar.showSnackbar(getString(Res.string.home_task_reopened)) }
            is HomeEffect.Failed -> scope.launch { snackbar.showSnackbar(getString(effect.error.messageRes)) }
        }
    }
    HomeScreen(state, snackbar, viewModel::onAction)
}
