package com.edmsplus.mobile.feature.websignin.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun HistoryRoute(onBack: () -> Unit) {
    val viewModel = koinViewModel<HistoryViewModel>()
    val state by viewModel.state.collectAsState()
    HistoryScreen(state, viewModel::retry, onBack)
}
