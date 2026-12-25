package com.edmsplus.mobile.feature.settings.more

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.settings.resources.Res
import com.edmsplus.mobile.feature.settings.resources.more_no_browser
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun MoreRoute(navigator: AppNavigator, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<MoreViewModel>()
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is MoreEffect.Navigate -> navigator.navigate(effect.key)
            MoreEffect.NoBrowser -> scope.launch { snackbarHostState.showSnackbar(getString(Res.string.more_no_browser)) }
        }
    }
    MoreScreen(state, viewModel::onAction, snackbarHostState, modifier)
}
