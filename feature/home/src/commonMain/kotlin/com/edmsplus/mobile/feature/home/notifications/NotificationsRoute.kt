package com.edmsplus.mobile.feature.home.notifications

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_all_marked_read
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun NotificationsRoute(navigator: AppNavigator, viewModel: NotificationsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is NotificationsEffect.Open -> navigator.navigate(effect.key)
            NotificationsEffect.Back -> navigator.back()
            NotificationsEffect.AllMarkedRead -> scope.launch { snackbar.showSnackbar(getString(Res.string.home_all_marked_read)) }
            is NotificationsEffect.Failed -> scope.launch { snackbar.showSnackbar(getString(effect.error.messageRes)) }
        }
    }
    NotificationsScreen(state, snackbar, viewModel::onAction)
}
