package com.edmsplus.mobile.feature.workspacetools.teams

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.Chat
import com.edmsplus.mobile.core.navigation.NewTeam
import com.edmsplus.mobile.core.navigation.TeamDetail
import com.edmsplus.mobile.core.ui.AppMessages
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.core.ui.toNavKey
import com.edmsplus.mobile.feature.workspacetools.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun TeamsRoute(navigator: AppNavigator) {
    val viewModel = koinViewModel<TeamsViewModel>()
    val state by viewModel.state.collectAsState()
    TeamsScreen(
        state = state,
        onOpen = { navigator.navigate(TeamDetail(it.value)) },
        onNew = { navigator.navigate(NewTeam) },
        onRetry = viewModel::retry,
        onBack = navigator::back,
    )
}

@Composable
fun TeamDetailRoute(teamId: String, navigator: AppNavigator) {
    val viewModel = koinViewModel<TeamDetailViewModel>(key = teamId) { parametersOf(teamId) }
    val state by viewModel.state.collectAsState()
    TeamDetailScreen(
        state = state,
        onOpenFile = { navigator.navigate(ItemTarget.File(it).toNavKey()) },
        onOpenChat = { navigator.navigate(Chat(it.value)) },
        onRetry = viewModel::retry,
        onBack = navigator::back,
    )
}

@Composable
fun NewTeamRoute(navigator: AppNavigator) {
    val viewModel = koinViewModel<NewTeamViewModel>()
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val appMessages = koinInject<AppMessages>()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            NewTeamEffect.Close -> navigator.back()
            NewTeamEffect.Created -> {
                appMessages.show(getString(Res.string.tools_message_team_created))
                navigator.back()
            }
            is NewTeamEffect.Failed ->
                scope.launch { snackbarHostState.showSnackbar(getString(effect.error.messageRes)) }
        }
    }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.hasChanges,
        onBackCompleted = { viewModel.onAction(NewTeamAction.Back) },
    )
    NewTeamScreen(state, viewModel::onAction, snackbarHostState)
}
