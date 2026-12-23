package com.edmsplus.mobile.feature.documents.detail

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_msg_copied_file
import com.edmsplus.mobile.feature.documents.resources.docs_msg_download_failed
import com.edmsplus.mobile.feature.documents.resources.docs_msg_downloaded
import com.edmsplus.mobile.feature.documents.resources.docs_msg_link_copied
import com.edmsplus.mobile.feature.documents.resources.docs_msg_moved_file
import com.edmsplus.mobile.feature.documents.resources.docs_msg_no_share_app
import com.edmsplus.mobile.feature.documents.resources.docs_msg_renamed
import com.edmsplus.mobile.feature.documents.resources.docs_msg_share_failed
import com.edmsplus.mobile.feature.documents.support.InterceptBack
import com.edmsplus.mobile.feature.documents.support.refusalText
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun FileDetailRoute(fileId: String, navigator: AppNavigator) {
    val viewModel: FileDetailViewModel = koinViewModel(key = "detail-$fileId") { parametersOf(fileId) }
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is DetailEffect.Navigate -> navigator.navigate(effect.key)
            DetailEffect.Close -> navigator.back()
            is DetailEffect.Message -> scope.launch { snackbar.showSnackbar(effect.message.text()) }
        }
    }
    InterceptBack(enabled = state.dialog != null) { viewModel.onAction(DetailAction.Dismiss) }
    FileDetailScreen(state, snackbar, navigator::back, viewModel::onAction)
}

private suspend fun DetailMessage.text(): String = when (this) {
    is DetailMessage.Downloaded -> getString(Res.string.docs_msg_downloaded, fileName)
    DetailMessage.DownloadFailed -> getString(Res.string.docs_msg_download_failed)
    DetailMessage.LinkCopied -> getString(Res.string.docs_msg_link_copied)
    DetailMessage.NoAppToShare -> getString(Res.string.docs_msg_no_share_app)
    DetailMessage.ShareFailed -> getString(Res.string.docs_msg_share_failed)
    is DetailMessage.Renamed -> getString(Res.string.docs_msg_renamed, name)
    is DetailMessage.Moved -> getString(Res.string.docs_msg_moved_file, destination)
    is DetailMessage.Copied -> getString(Res.string.docs_msg_copied_file, destination)
    is DetailMessage.Refused -> reason.refusalText()
    is DetailMessage.Failed -> getString(error.messageRes)
}
