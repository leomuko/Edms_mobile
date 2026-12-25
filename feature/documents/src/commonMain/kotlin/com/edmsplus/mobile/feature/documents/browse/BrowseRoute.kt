package com.edmsplus.mobile.feature.documents.browse

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.Upload
import com.edmsplus.mobile.core.platform.rememberFilePicker
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_msg_copied
import com.edmsplus.mobile.feature.documents.resources.docs_msg_deleted
import com.edmsplus.mobile.feature.documents.resources.docs_msg_folder_created
import com.edmsplus.mobile.feature.documents.resources.docs_msg_moved
import com.edmsplus.mobile.feature.documents.resources.docs_msg_picker_unavailable
import com.edmsplus.mobile.feature.documents.resources.docs_msg_renamed
import com.edmsplus.mobile.feature.documents.resources.docs_msg_restored
import com.edmsplus.mobile.feature.documents.resources.docs_undo
import com.edmsplus.mobile.feature.documents.support.IntakeOutcome
import com.edmsplus.mobile.feature.documents.support.InterceptBack
import com.edmsplus.mobile.feature.documents.support.PickedSourceHolder
import com.edmsplus.mobile.feature.documents.support.itemsText
import com.edmsplus.mobile.feature.documents.support.refusalText
import com.edmsplus.mobile.feature.documents.support.toKeyArg
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The Documents tab root ([folderId] is the root id) and every folder below it. */
@Composable
fun BrowseRoute(folderId: String, navigator: AppNavigator) {
    val viewModel: BrowseViewModel = koinViewModel(key = "browse-$folderId") { parametersOf(folderId) }
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val picker = rememberFilePicker()
    val holder: PickedSourceHolder = koinInject()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is BrowseEffect.Navigate -> navigator.navigate(effect.key)
            BrowseEffect.Close -> navigator.back()
            is BrowseEffect.PickSources -> scope.launch {
                val result = if (effect.photos) picker.pickPhotos() else picker.pickFiles()
                when (holder.accept(result)) {
                    IntakeOutcome.Handed -> navigator.navigate(Upload(effect.destination.toKeyArg()))
                    IntakeOutcome.Unavailable -> snackbar.showSnackbar(getString(Res.string.docs_msg_picker_unavailable))
                    IntakeOutcome.Nothing -> Unit
                }
            }
            is BrowseEffect.Message -> scope.launch { showMessage(snackbar, effect.message, viewModel::onAction) }
        }
    }
    InterceptBack(enabled = state.selecting) { viewModel.onAction(BrowseAction.ClearSelection) }
    InterceptBack(enabled = state.dialog != null) { viewModel.onAction(BrowseAction.DismissDialog) }

    BrowseScreen(
        state = state,
        snackbarHost = snackbar,
        onAction = viewModel::onAction,
        onBack = navigator::back,
    )
}

private suspend fun showMessage(host: SnackbarHostState, message: BrowseMessage, onAction: (BrowseAction) -> Unit) {
    when (message) {
        is BrowseMessage.Deleted -> {
            val text = getString(Res.string.docs_msg_deleted, itemsText(message.count, message.firstName))
            val result = host.showSnackbar(text, actionLabel = getString(Res.string.docs_undo), duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onAction(BrowseAction.UndoDelete(message.undo, message.firstName))
        }
        else -> host.showSnackbar(message.text())
    }
}

private suspend fun BrowseMessage.text(): String = when (this) {
    is BrowseMessage.FolderCreated -> getString(Res.string.docs_msg_folder_created, name)
    is BrowseMessage.Renamed -> getString(Res.string.docs_msg_renamed, name)
    is BrowseMessage.Moved -> getString(Res.string.docs_msg_moved, itemsText(count, firstName), destination)
    is BrowseMessage.Copied -> getString(Res.string.docs_msg_copied, itemsText(count, firstName), destination)
    is BrowseMessage.Restored -> getString(Res.string.docs_msg_restored, itemsText(count, firstName))
    is BrowseMessage.Refused -> reason.refusalText()
    is BrowseMessage.Failed -> getString(error.messageRes)
    is BrowseMessage.Deleted -> getString(Res.string.docs_msg_deleted, itemsText(count, firstName))
}
