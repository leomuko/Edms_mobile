package com.edmsplus.mobile.feature.planner.meetings

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.MeetingDetail
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.planner.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun MeetingsRoute(navigator: AppNavigator, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<MeetingsViewModel>()
    val state by viewModel.state.collectAsState()
    MeetingsScreen(
        state = state,
        onAction = viewModel::onAction,
        onOpen = { navigator.navigate(MeetingDetail(it.value)) },
        onBack = navigator::back,
        modifier = modifier,
    )
}

@Composable
fun MeetingDetailRoute(meetingId: String, navigator: AppNavigator, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<MeetingDetailViewModel>(key = meetingId) { parametersOf(meetingId) }
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    CollectEffects(viewModel.effects) { effect ->
        scope.launch {
            snackbarHostState.showSnackbar(
                getString(
                    when (effect) {
                        is MeetingDetailEffect.Failed -> effect.error.messageRes
                        is MeetingDetailEffect.Message -> when (effect.message) {
                            MeetingMessage.AttendanceSaved -> Res.string.planner_message_attendance
                            MeetingMessage.ActionCompleted -> Res.string.planner_message_action_done
                            MeetingMessage.ActionReopened -> Res.string.planner_message_action_reopened
                            MeetingMessage.MinutesAcknowledged -> Res.string.planner_message_acknowledged
                        }
                    },
                ),
            )
        }
    }

    MeetingDetailScreen(state, viewModel::onAction, navigator::back, snackbarHostState, modifier)
}
