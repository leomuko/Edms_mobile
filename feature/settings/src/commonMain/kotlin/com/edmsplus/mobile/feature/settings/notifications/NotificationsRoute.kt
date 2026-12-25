package com.edmsplus.mobile.feature.settings.notifications

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.platform.rememberNotificationPermission
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.settings.resources.Res
import com.edmsplus.mobile.feature.settings.resources.notifications_quiet_differ
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun NotificationsRoute(navigator: AppNavigator, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<NotificationsViewModel>()
    val state by viewModel.state.collectAsState()
    val permission = rememberNotificationPermission()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            NotificationsEffect.QuietTimesMustDiffer ->
                scope.launch { snackbarHostState.showSnackbar(getString(Res.string.notifications_quiet_differ)) }
            is NotificationsEffect.Failed -> scope.launch { snackbarHostState.showSnackbar(getString(effect.error.messageRes)) }
        }
    }

    NotificationsScreen(
        state = state,
        permission = permission.status,
        onAction = viewModel::onAction,
        onPushToggle = { turnOn ->
            when (val decision = NotificationRules.pushDecision(permission.status, turnOn)) {
                is PushDecision.Apply -> viewModel.onAction(NotificationsAction.SetPush(decision.enabled))
                PushDecision.RequestPermission -> scope.launch {
                    val result = permission.request()
                    if (NotificationRules.pushDecision(result, true) is PushDecision.Apply) {
                        viewModel.onAction(NotificationsAction.SetPush(true))
                    }
                }
                PushDecision.OpenSystemSettings -> permission.openSettings()
            }
        },
        onOpenSystemSettings = permission::openSettings,
        onBack = navigator::back,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}
