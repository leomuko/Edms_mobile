package com.edmsplus.mobile.feature.settings.applock

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.settings.resources.Res
import com.edmsplus.mobile.feature.settings.resources.app_lock_check_failed
import com.edmsplus.mobile.feature.settings.resources.app_lock_off
import com.edmsplus.mobile.feature.settings.resources.app_lock_on
import com.edmsplus.mobile.feature.settings.resources.app_lock_prompt_off
import com.edmsplus.mobile.feature.settings.resources.app_lock_prompt_on
import com.edmsplus.mobile.feature.settings.resources.app_lock_prompt_subtitle
import com.edmsplus.mobile.feature.settings.resources.app_lock_too_many
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AppLockRoute(navigator: AppNavigator, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<AppLockViewModel>()
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val promptOn = stringResource(Res.string.app_lock_prompt_on)
    val promptOff = stringResource(Res.string.app_lock_prompt_off)
    val promptSubtitle = stringResource(Res.string.app_lock_prompt_subtitle)

    // The user may have set up a screen lock in system settings and come back.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.onAction(AppLockAction.Refresh) }
    }

    CollectEffects(viewModel.effects) { effect ->
        val message = when (effect) {
            is AppLockEffect.Result -> if (effect.turnedOn) Res.string.app_lock_on else Res.string.app_lock_off
            AppLockEffect.TooManyAttempts -> Res.string.app_lock_too_many
            AppLockEffect.CheckFailed -> Res.string.app_lock_check_failed
        }
        scope.launch { snackbarHostState.showSnackbar(getString(message)) }
    }

    AppLockScreen(
        state = state,
        onToggle = { turnOn ->
            viewModel.onAction(AppLockAction.Toggle(turnOn, if (turnOn) promptOn else promptOff, promptSubtitle))
        },
        onBack = navigator::back,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}
