package com.edmsplus.mobile.feature.workspacetools.recyclebin

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.workspacetools.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun RecycleBinRoute(navigator: AppNavigator) {
    val viewModel = koinViewModel<RecycleBinViewModel>()
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    CollectEffects(viewModel.effects) { effect ->
        scope.launch {
            val message = when (effect) {
                is RecycleBinEffect.Restored -> getString(Res.string.tools_message_restored, effect.name)
                is RecycleBinEffect.Deleted -> getString(Res.string.tools_message_deleted, effect.name)
                is RecycleBinEffect.Failed -> getString(effect.error.messageRes)
            }
            snackbarHostState.showSnackbar(message)
        }
    }
    RecycleBinScreen(state, viewModel::onAction, navigator::back, snackbarHostState)
}
