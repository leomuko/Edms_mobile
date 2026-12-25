package com.edmsplus.mobile.feature.documents.preview

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.Preview
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_msg_download_failed
import com.edmsplus.mobile.feature.documents.resources.docs_msg_downloaded
import com.edmsplus.mobile.feature.documents.resources.docs_msg_no_open_app
import com.edmsplus.mobile.feature.documents.resources.docs_msg_open_failed
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun PreviewRoute(key: Preview, navigator: AppNavigator) {
    val viewModel: PreviewViewModel = koinViewModel(key = "preview-${key.fileId}-${key.versionId}") { parametersOf(key.fileId, key.versionId) }
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    CollectEffects(viewModel.messages) { message ->
        val text = when (message) {
            is PreviewMessage.Downloaded -> getString(Res.string.docs_msg_downloaded, message.fileName)
            PreviewMessage.DownloadFailed -> getString(Res.string.docs_msg_download_failed)
            PreviewMessage.NoAppToOpen -> getString(Res.string.docs_msg_no_open_app)
            PreviewMessage.OpenFailed -> getString(Res.string.docs_msg_open_failed)
            is PreviewMessage.Failed -> getString(message.error.messageRes)
        }
        scope.launch { snackbar.showSnackbar(text) }
    }
    PreviewScreen(state, snackbar, navigator::back, viewModel::onAction)
}
