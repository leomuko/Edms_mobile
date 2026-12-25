package com.edmsplus.mobile.feature.workflows.detail

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.Preview
import com.edmsplus.mobile.core.navigation.SignDocument
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_message_approved
import com.edmsplus.mobile.feature.workflows.resources.wf_message_delegated
import com.edmsplus.mobile.feature.workflows.resources.wf_message_rejected
import com.edmsplus.mobile.feature.workflows.resources.wf_message_reloaded
import com.edmsplus.mobile.feature.workflows.resources.wf_message_sent_back
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun WorkflowDetailRoute(workflowId: String, navigator: AppNavigator) {
    val viewModel = koinViewModel<WorkflowDetailViewModel>(key = "workflow-$workflowId") { parametersOf(WorkflowId(workflowId)) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is WorkflowDetailEffect.ShowMessage -> {
                val text = getString(effect.message.res())
                scope.launch { snackbars.showSnackbar(text) }
            }
        }
    }

    WorkflowDetailScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = navigator::back,
        onOpenFile = { navigator.navigate(Preview(it.value)) },
        onReviewAndSign = { navigator.navigate(SignDocument(workflowId)) },
        snackbarHostState = snackbars,
    )
}

private fun DetailMessage.res() = when (this) {
    DetailMessage.Approved -> Res.string.wf_message_approved
    DetailMessage.Rejected -> Res.string.wf_message_rejected
    DetailMessage.SentBack -> Res.string.wf_message_sent_back
    DetailMessage.Delegated -> Res.string.wf_message_delegated
    DetailMessage.Reloaded -> Res.string.wf_message_reloaded
}
