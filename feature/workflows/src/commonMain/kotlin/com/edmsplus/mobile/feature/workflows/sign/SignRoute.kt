package com.edmsplus.mobile.feature.workflows.sign

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.CreateSignature
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_document_signed
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun SignRoute(workflowId: String, navigator: AppNavigator) {
    val viewModel = koinViewModel<SignViewModel>(key = "sign-$workflowId") { parametersOf(WorkflowId(workflowId)) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            SignEffect.CreateSignature -> navigator.navigate(CreateSignature(returnToSigning = true))
            is SignEffect.DocumentSigned -> {
                // The last document gets the finished screen instead.
                if (effect.number < effect.of) {
                    val text = getString(Res.string.wf_sign_document_signed, effect.number, effect.of)
                    scope.launch { snackbars.showSnackbar(text) }
                }
            }
        }
    }

    SignScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = navigator::back,
        onCreateSignature = { navigator.navigate(CreateSignature(returnToSigning = true)) },
        snackbarHostState = snackbars,
    )
}
