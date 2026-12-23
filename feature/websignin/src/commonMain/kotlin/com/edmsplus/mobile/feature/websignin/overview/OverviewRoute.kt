package com.edmsplus.mobile.feature.websignin.overview

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.edmsplus.mobile.core.navigation.EdmsKey
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.websignin.common.message
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun OverviewRoute(onBack: () -> Unit, onNavigate: (EdmsKey) -> Unit) {
    val viewModel = koinViewModel<OverviewViewModel>()
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    CollectEffects(viewModel.effects) { feedback -> scope.launch { snackbar.showSnackbar(feedback.message()) } }
    OverviewScreen(state, viewModel::onAction, onBack, onNavigate, snackbar)
}
