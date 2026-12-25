package com.edmsplus.mobile.feature.workflows.signature

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.platform.PickResult
import com.edmsplus.mobile.core.platform.rememberFilePicker
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_create_code_not_sent
import com.edmsplus.mobile.feature.workflows.resources.wf_create_code_sent
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CreateSignatureRoute(returnToSigning: Boolean, navigator: AppNavigator) {
    val viewModel = koinViewModel<CreateSignatureViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val picker = rememberFilePicker()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            CreateSignatureEffect.Finished -> navigator.back()
            CreateSignatureEffect.CodeSent -> scope.launch { snackbars.showSnackbar(getString(Res.string.wf_create_code_sent)) }
            CreateSignatureEffect.CodeNotSent -> scope.launch { snackbars.showSnackbar(getString(Res.string.wf_create_code_not_sent)) }
        }
    }

    CreateSignatureScreen(
        state = state,
        returnToSigning = returnToSigning,
        onAction = viewModel::onAction,
        onChooseImage = {
            scope.launch {
                val picked = picker.pickPhotos(allowMultiple = false) as? PickResult.Picked ?: return@launch
                val file = picked.files.first()
                val problem = checkSignatureImage(file.mimeType, file.sizeBytes)
                if (problem != null) return@launch viewModel.onAction(CreateSignatureAction.ImageRejected(problem))
                val bytes = try {
                    file.read()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    return@launch viewModel.onAction(CreateSignatureAction.ImageRejected(ImageProblem.Unreadable))
                }
                if (bytes.size > MAX_IMAGE_BYTES) return@launch viewModel.onAction(CreateSignatureAction.ImageRejected(ImageProblem.TooLarge))
                viewModel.onAction(CreateSignatureAction.ImagePicked(FileContent.Bytes(bytes, file.mimeType)))
            }
        },
        onBack = navigator::back,
        snackbarHostState = snackbars,
    )
}
