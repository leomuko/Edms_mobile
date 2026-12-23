package com.edmsplus.mobile.feature.planner.calendar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.ui.CollectEffects
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CalendarRoute(navigator: AppNavigator, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<CalendarViewModel>()
    val state by viewModel.state.collectAsState()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is CalendarEffect.Navigate -> navigator.navigate(effect.key)
        }
    }

    CalendarScreen(state, viewModel::onAction, navigator::back, modifier)
}
