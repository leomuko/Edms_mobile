package com.edmsplus.mobile.feature.demo.controls

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.edmsplus.mobile.core.datafake.Scenario
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.demo.resources.Res
import com.edmsplus.mobile.feature.demo.resources.demo_done_notification
import com.edmsplus.mobile.feature.demo.resources.demo_done_reset
import com.edmsplus.mobile.feature.demo.resources.demo_done_scenario
import com.edmsplus.mobile.feature.demo.resources.demo_done_signature
import com.edmsplus.mobile.feature.demo.resources.demo_done_web_sign_in
import com.edmsplus.mobile.feature.demo.resources.demo_web_sign_in_off
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun DemoControlsRoute(onBack: () -> Unit, viewModel: DemoControlsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    // The catalog is a view inside this screen, so it needs no navigation key.
    var showCatalog by rememberSaveable { mutableStateOf(false) }

    CollectEffects(viewModel.effects) { effect ->
        snackbar.currentSnackbarData?.dismiss()
        snackbar.showSnackbar(
            when (effect) {
                is DemoControlsEffect.ScenarioChanged -> getString(Res.string.demo_done_scenario, effect.scenario.label())
                DemoControlsEffect.WebSignInStarted -> getString(Res.string.demo_done_web_sign_in)
                DemoControlsEffect.WebSignInNotSetUp -> getString(Res.string.demo_web_sign_in_off)
                DemoControlsEffect.NotificationAdded -> getString(Res.string.demo_done_notification)
                DemoControlsEffect.SignatureCleared -> getString(Res.string.demo_done_signature)
                DemoControlsEffect.DataReset -> getString(Res.string.demo_done_reset)
            },
        )
    }

    if (showCatalog) {
        CatalogScreen(onBack = { showCatalog = false })
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = true,
            onBackCompleted = { showCatalog = false },
        )
    } else {
        DemoControlsScreen(
            state = state,
            snackbar = snackbar,
            onAction = viewModel::onAction,
            onOpenCatalog = { showCatalog = true },
            onBack = onBack,
        )
    }
}

// Scenario names are proper nouns of the demo, kept short for the snackbar.
private fun Scenario.label(): String = when (this) {
    Scenario.Normal -> "Normal"
    Scenario.Slow -> "Slow"
    Scenario.Empty -> "Empty"
    Scenario.Error -> "Error"
    Scenario.NoPermission -> "No permission"
}
