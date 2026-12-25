package com.edmsplus.mobile.feature.websignin.setup

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.edmsplus.mobile.core.platform.AppInfo
import com.edmsplus.mobile.core.platform.QrScanResult
import com.edmsplus.mobile.core.platform.SecureScreen
import com.edmsplus.mobile.core.platform.rememberQrScanner
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.websignin.common.message
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun SetupRoute(onClose: () -> Unit) {
    val viewModel = koinViewModel<SetupViewModel>()
    val state by viewModel.state.collectAsState()
    val appInfo = koinInject<AppInfo>()
    val scanner = rememberQrScanner()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // The setup code and the backup codes are on this screen: no screenshots outside the demo build.
    SecureScreen(enabled = !appInfo.isDemo)
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = true,
        onBackCompleted = { viewModel.onAction(SetupAction.BackPressed) },
    )
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is SetupEffect.Message -> scope.launch { snackbar.showSnackbar(effect.feedback.message()) }
            SetupEffect.Close -> onClose()
        }
    }
    SetupScreen(
        state = state,
        onAction = viewModel::onAction,
        onScanQr = {
            scope.launch {
                when (val result = scanner.scan()) {
                    is QrScanResult.Scanned -> viewModel.onAction(SetupAction.QrScanned(result.value))
                    QrScanResult.Cancelled -> Unit
                    is QrScanResult.Unavailable -> viewModel.onAction(SetupAction.QrUnavailable)
                }
            }
        },
        snackbar = snackbar,
    )
}
