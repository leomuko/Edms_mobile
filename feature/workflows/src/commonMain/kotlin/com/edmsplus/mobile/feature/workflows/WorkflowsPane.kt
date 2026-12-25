package com.edmsplus.mobile.feature.workflows

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.WorkFilter
import com.edmsplus.mobile.core.navigation.WorkflowDetail
import com.edmsplus.mobile.feature.workflows.list.WorkflowListScreen
import com.edmsplus.mobile.feature.workflows.list.WorkflowListViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * The Workflows pane of the Work tab. The shell hosts it under its own title and the Workflows | Tasks switch,
 * so the pane has no top bar. [initialFilter] is what the Home counters ask for.
 */
@Composable
fun WorkflowsPane(navigator: AppNavigator, modifier: Modifier = Modifier, initialFilter: WorkFilter = WorkFilter.Default) {
    // The key makes a different starting filter a fresh list instead of reusing what the user last chose.
    val viewModel = koinViewModel<WorkflowListViewModel>(key = "workflows-$initialFilter") { parametersOf(initialFilter) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    WorkflowListScreen(
        state = state,
        onAction = viewModel::onAction,
        onOpen = { navigator.navigate(WorkflowDetail(it.value)) },
        modifier = modifier,
    )
}
