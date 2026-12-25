package com.edmsplus.mobile.feature.tasks

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.edmsplus.mobile.core.domain.tasks.TaskAssignment
import com.edmsplus.mobile.core.domain.tasks.TaskView
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.WorkFilter
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.tasks.list.TasksAction
import com.edmsplus.mobile.feature.tasks.list.TasksEffect
import com.edmsplus.mobile.feature.tasks.list.TasksMode
import com.edmsplus.mobile.feature.tasks.list.TasksScreen
import com.edmsplus.mobile.feature.tasks.list.TasksViewModel
import com.edmsplus.mobile.feature.tasks.resources.Res
import com.edmsplus.mobile.feature.tasks.resources.tasks_completed_snackbar
import com.edmsplus.mobile.feature.tasks.resources.tasks_undo
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel

/**
 * The Tasks pane of the Work tab. The shell hosts it under its title and the Workflows | Tasks switch;
 * this owns everything inside: search, chips, list or month, and the New task button.
 * [initialFilter] [WorkFilter.DueToday] and [WorkFilter.Overdue] open the user's own tasks
 * in the Today view, which lists overdue first, so the list matches the number tapped on Home.
 */
@Composable
fun TasksPane(
    navigator: AppNavigator,
    modifier: Modifier = Modifier,
    initialFilter: WorkFilter = WorkFilter.Default,
) {
    val viewModel = koinViewModel<TasksViewModel>()
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(initialFilter) {
        if (initialFilter == WorkFilter.DueToday || initialFilter == WorkFilter.Overdue) {
            viewModel.onAction(TasksAction.SelectMode(TasksMode.List))
            viewModel.onAction(TasksAction.SelectView(TaskView.TODAY))
            viewModel.onAction(TasksAction.SelectAssignment(TaskAssignment.ASSIGNED_TO_ME))
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAction(TasksAction.Resumed) }

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is TasksEffect.Navigate -> navigator.navigate(effect.key)
            is TasksEffect.Completed -> scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = getString(Res.string.tasks_completed_snackbar, effect.title),
                    actionLabel = getString(Res.string.tasks_undo),
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.onAction(TasksAction.Undo(effect.taskId))
            }
            is TasksEffect.Failed -> scope.launch {
                snackbarHostState.showSnackbar(getString(effect.error.messageRes))
            }
        }
    }

    TasksScreen(state, viewModel::onAction, snackbarHostState, modifier)
}
