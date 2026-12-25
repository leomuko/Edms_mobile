package com.edmsplus.mobile.feature.tasks.detail

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.TaskDetail
import com.edmsplus.mobile.core.navigation.TaskEdit
import com.edmsplus.mobile.core.ui.AppMessages
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.tasks.resources.Res
import com.edmsplus.mobile.feature.tasks.resources.tasks_message_completed
import com.edmsplus.mobile.feature.tasks.resources.tasks_message_deleted
import com.edmsplus.mobile.feature.tasks.resources.tasks_message_duplicated
import com.edmsplus.mobile.feature.tasks.resources.tasks_message_reopened
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun TaskDetailRoute(taskId: String, navigator: AppNavigator, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<TaskDetailViewModel>(key = taskId) { parametersOf(taskId) }
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val appMessages = koinInject<AppMessages>()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is TaskDetailEffect.Navigate -> navigator.navigate(effect.key)
            TaskDetailEffect.Deleted -> {
                appMessages.show(getString(Res.string.tasks_message_deleted))
                navigator.back()
            }
            is TaskDetailEffect.Duplicated -> {
                appMessages.show(getString(Res.string.tasks_message_duplicated))
                // A copy usually needs a new date or owner, so it opens for editing. Its detail sits underneath,
                // so saving returns to the copy and not to the original.
                navigator.navigate(TaskDetail(effect.copyId))
                navigator.navigate(TaskEdit(taskId = effect.copyId))
            }
            is TaskDetailEffect.Message -> scope.launch {
                snackbarHostState.showSnackbar(
                    getString(
                        when (effect.message) {
                            TaskMessage.Completed -> Res.string.tasks_message_completed
                            TaskMessage.Reopened -> Res.string.tasks_message_reopened
                        },
                    ),
                )
            }
            is TaskDetailEffect.Failed -> scope.launch { snackbarHostState.showSnackbar(getString(effect.error.messageRes)) }
        }
    }

    TaskDetailScreen(state, viewModel::onAction, navigator::back, snackbarHostState, modifier)
}
