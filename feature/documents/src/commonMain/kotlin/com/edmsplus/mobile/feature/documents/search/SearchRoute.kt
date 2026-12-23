package com.edmsplus.mobile.feature.documents.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.ui.CollectEffects
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SearchRoute(navigator: AppNavigator) {
    val viewModel: SearchViewModel = koinViewModel()
    val state by viewModel.state.collectAsState()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is SearchEffect.Navigate -> navigator.navigate(effect.key)
        }
    }
    SearchScreen(state, onBack = navigator::back, onAction = viewModel::onAction)
}
