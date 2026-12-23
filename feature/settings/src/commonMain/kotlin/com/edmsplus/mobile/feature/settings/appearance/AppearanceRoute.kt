package com.edmsplus.mobile.feature.settings.appearance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.navigation.AppNavigator
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AppearanceRoute(navigator: AppNavigator, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<AppearanceViewModel>()
    val state by viewModel.state.collectAsState()
    AppearanceScreen(state, viewModel::onAction, navigator::back, modifier)
}
