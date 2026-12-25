package com.edmsplus.mobile.feature.websignin.offline

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.edmsplus.mobile.core.platform.AppInfo
import com.edmsplus.mobile.core.platform.SecureScreen
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.websignin.common.TickWhileVisible
import com.edmsplus.mobile.feature.websignin.common.message
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun OfflineCodeRoute(onBack: () -> Unit) {
    val viewModel = koinViewModel<OfflineCodeViewModel>()
    val state by viewModel.state.collectAsState()
    val appInfo = koinInject<AppInfo>()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    SecureScreen(enabled = !appInfo.isDemo)
    TickWhileVisible { viewModel.onAction(OfflineCodeAction.Tick) }
    CollectEffects(viewModel.effects) { feedback -> scope.launch { snackbar.showSnackbar(feedback.message()) } }
    OfflineCodeScreen(state, viewModel::onAction, onBack, snackbar)
}
