package com.edmsplus.mobile.feature.home.needsaction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.home.common.EveryMinuteWhileVisible
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun NeedsActionRoute(navigator: AppNavigator, viewModel: NeedsActionViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    EveryMinuteWhileVisible { viewModel.onAction(NeedsActionAction.Tick) }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is NeedsActionEffect.Open -> navigator.navigate(effect.key)
            NeedsActionEffect.Back -> navigator.back()
        }
    }
    NeedsActionScreen(state, viewModel::onAction)
}
