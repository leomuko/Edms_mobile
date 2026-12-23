package com.edmsplus.mobile.feature.websignin.devices

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.websignin.common.message
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun DevicesRoute(onBack: () -> Unit) {
    val viewModel = koinViewModel<DevicesViewModel>()
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is DevicesEffect.Message -> scope.launch { snackbar.showSnackbar(effect.feedback.message()) }
            DevicesEffect.Close -> onBack()
        }
    }
    DevicesScreen(state, viewModel::onAction, onBack, snackbar)
}
