package com.edmsplus.mobile.feature.planner.event

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.EventEdit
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
fun EventDetailRoute(eventId: String, navigator: AppNavigator, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<EventDetailViewModel>(key = eventId) { parametersOf(eventId) }
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val appMessages = koinInject<AppMessages>()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is EventDetailEffect.Edit -> navigator.navigate(EventEdit(effect.eventId))
            EventDetailEffect.Deleted -> {
                appMessages.show(getString(Res.string.planner_message_deleted))
                navigator.back()
            }
            is EventDetailEffect.Failed ->
                scope.launch { snackbarHostState.showSnackbar(getString(effect.error.messageRes)) }
        }
    }

    EventDetailScreen(state, viewModel::onAction, navigator::back, snackbarHostState, modifier)
}
