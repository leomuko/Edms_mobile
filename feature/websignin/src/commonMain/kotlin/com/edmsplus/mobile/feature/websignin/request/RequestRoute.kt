package com.edmsplus.mobile.feature.websignin.request

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.edmsplus.mobile.core.platform.AppInfo
import com.edmsplus.mobile.core.platform.SecureScreen
import com.edmsplus.mobile.core.platform.UrlOpener
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.websignin.common.TickWhileVisible
import com.edmsplus.mobile.feature.websignin.common.message
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

// ASSUMPTION(api): the page where the user changes their password comes from the real workspace configuration.
private const val CHANGE_PASSWORD_URL = "https://edmsplus.example.com/account/password"

@Composable
internal fun RequestRoute(requestId: String, onBack: () -> Unit) {
    val viewModel = koinViewModel<RequestViewModel>(parameters = { parametersOf(requestId) })
    val state by viewModel.state.collectAsState()
    val appInfo = koinInject<AppInfo>()
    val urlOpener = koinInject<UrlOpener>()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    SecureScreen(enabled = !appInfo.isDemo)
    TickWhileVisible { viewModel.onAction(RequestAction.Tick) }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is RequestEffect.Message -> scope.launch { snackbar.showSnackbar(effect.feedback.message()) }
        }
    }
    RequestScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        onChangePassword = { urlOpener.open(CHANGE_PASSWORD_URL) },
        snackbar = snackbar,
    )
}
