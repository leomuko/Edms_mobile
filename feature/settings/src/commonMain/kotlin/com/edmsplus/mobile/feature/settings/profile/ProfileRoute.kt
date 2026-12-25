package com.edmsplus.mobile.feature.settings.profile

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.platform.PickResult
import com.edmsplus.mobile.core.platform.rememberFilePicker
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.settings.resources.Res
import com.edmsplus.mobile.feature.settings.resources.profile_photo_not_accepted
import com.edmsplus.mobile.feature.settings.resources.profile_photo_updated
import com.edmsplus.mobile.feature.settings.resources.profile_saved
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ProfileRoute(navigator: AppNavigator, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<ProfileViewModel>()
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val picker = rememberFilePicker()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is ProfileEffect.Navigate -> navigator.navigate(effect.key)
            ProfileEffect.Close -> navigator.back()
            ProfileEffect.Saved -> scope.launch { snackbarHostState.showSnackbar(getString(Res.string.profile_saved)) }
            ProfileEffect.PhotoUpdated -> scope.launch { snackbarHostState.showSnackbar(getString(Res.string.profile_photo_updated)) }
            ProfileEffect.PhotoNotAccepted -> scope.launch { snackbarHostState.showSnackbar(getString(Res.string.profile_photo_not_accepted)) }
            is ProfileEffect.Failed -> scope.launch { snackbarHostState.showSnackbar(getString(effect.error.messageRes)) }
        }
    }
    // Back while editing leaves edit mode (asking first when there are changes) instead of the screen.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.editing,
        onBackCompleted = { viewModel.onAction(ProfileAction.Back) },
    )

    ProfileScreen(
        state = state,
        onAction = viewModel::onAction,
        onChangePhoto = {
            scope.launch {
                val picked = (picker.pickPhotos(allowMultiple = false, maxItems = 1) as? PickResult.Picked)?.files?.firstOrNull()
                    ?: return@launch
                if (!ProfileRules.isPhotoAcceptable(picked.mimeType, picked.sizeBytes)) {
                    viewModel.onAction(ProfileAction.PhotoRejected)
                    return@launch
                }
                val bytes = try {
                    picked.read()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                if (bytes == null || bytes.size > ProfileRules.MAX_PHOTO_BYTES) {
                    viewModel.onAction(ProfileAction.PhotoRejected)
                } else {
                    viewModel.onAction(ProfileAction.PhotoPicked(FileContent.Bytes(bytes, picked.mimeType)))
                }
            }
        },
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}
