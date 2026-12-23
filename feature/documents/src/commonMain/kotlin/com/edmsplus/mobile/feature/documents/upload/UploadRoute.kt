package com.edmsplus.mobile.feature.documents.upload

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.Upload
import com.edmsplus.mobile.core.platform.rememberFilePicker
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_msg_picker_unavailable
import com.edmsplus.mobile.feature.documents.support.IntakeOutcome
import com.edmsplus.mobile.feature.documents.support.InterceptBack
import com.edmsplus.mobile.feature.documents.support.PickedSourceHolder
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun UploadRoute(key: Upload, navigator: AppNavigator) {
    val viewModel: UploadViewModel = koinViewModel(key = "upload-${key.destinationFolderId}") { parametersOf(key.destinationFolderId) }
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val picker = rememberFilePicker()
    val holder: PickedSourceHolder = koinInject()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is UploadEffect.Navigate -> navigator.navigate(effect.key)
            UploadEffect.Close -> navigator.back()
            is UploadEffect.PickSources -> scope.launch {
                val result = if (effect.photos) picker.pickPhotos() else picker.pickFiles()
                when (holder.accept(result)) {
                    IntakeOutcome.Handed -> viewModel.onAction(UploadAction.CheckHandedOver)
                    IntakeOutcome.Unavailable -> snackbar.showSnackbar(getString(Res.string.docs_msg_picker_unavailable))
                    IntakeOutcome.Nothing -> Unit
                }
            }
        }
    }
    // A scan finished while this screen was underneath leaves its pages in the holder.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAction(UploadAction.CheckHandedOver) }
    InterceptBack { viewModel.onAction(UploadAction.BackPressed) }
    UploadScreen(state, snackbar, viewModel::onAction)
}
