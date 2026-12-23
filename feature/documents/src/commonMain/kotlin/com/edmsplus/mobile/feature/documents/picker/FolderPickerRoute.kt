package com.edmsplus.mobile.feature.documents.picker

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.FolderPicker
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.documents.support.InterceptBack
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun FolderPickerRoute(key: FolderPicker, navigator: AppNavigator) {
    val viewModel: FolderPickerViewModel = koinViewModel(key = "picker-${key.requestId}") {
        parametersOf(FolderPickerArgs(key.requestId, key.purpose, key.startFolderId, key.excludeItemId))
    }
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            PickerEffect.Close -> navigator.back()
            is PickerEffect.Failed -> scope.launch { snackbar.showSnackbar(getString(effect.error.messageRes)) }
        }
    }
    // System back goes up a level first, like the arrow.
    InterceptBack { viewModel.onAction(PickerAction.Up) }
    FolderPickerScreen(state, snackbar, viewModel::onAction)
}
