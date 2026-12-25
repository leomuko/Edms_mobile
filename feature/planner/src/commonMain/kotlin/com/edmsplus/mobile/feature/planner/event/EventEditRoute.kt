package com.edmsplus.mobile.feature.planner.event

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.ui.AppMessages
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.planner.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun EventEditRoute(args: EventEditArgs, navigator: AppNavigator, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<EventEditViewModel>(key = args.toString()) { parametersOf(args) }
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val appMessages = koinInject<AppMessages>()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            EventEditEffect.Close -> navigator.back()
            is EventEditEffect.Saved -> {
                val message = if (effect.created) Res.string.planner_message_created else Res.string.planner_message_saved
                appMessages.show(getString(message))
                navigator.back()
            }
            is EventEditEffect.Failed ->
                scope.launch { snackbarHostState.showSnackbar(getString(effect.error.messageRes)) }
        }
    }
    // The system back gesture asks about unsaved changes the same way the arrow does.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.hasChanges,
        onBackCompleted = { viewModel.onAction(EventEditAction.Back) },
    )

    EventEditScreen(state, viewModel::onAction, snackbarHostState, modifier)
}
