package com.edmsplus.mobile.feature.inbox.memos.compose

import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.MemoDetail
import com.edmsplus.mobile.core.navigation.NewMemo
import com.edmsplus.mobile.core.platform.PickResult
import com.edmsplus.mobile.core.platform.rememberFilePicker
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.inbox.common.InboxNotice
import com.edmsplus.mobile.feature.inbox.common.InboxNotices
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_picker_unavailable
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun NewMemoRoute(key: NewMemo, navigator: AppNavigator) {
    val viewModel = koinViewModel<NewMemoViewModel>(parameters = { parametersOf(key.draftId) })
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notices = koinInject<InboxNotices>()
    val picker = rememberFilePicker()
    val pickerUnavailable = stringResource(Res.string.inbox_picker_unavailable)
    val scrollState = rememberScrollState()
    val fieldOffsets = remember { mutableStateMapOf<MemoField, Int>() }

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is NewMemoEffect.ScrollTo -> scrollState.animateScrollTo(fieldOffsets[effect.field] ?: 0)
            is NewMemoEffect.Failed -> {
                val text = getString(effect.error.messageRes)
                scope.launch { snackbar.showSnackbar(text) }
            }
            is NewMemoEffect.Leave -> {
                if (effect.draftKept) notices.post(InboxNotice.DraftSaved)
                navigator.back()
            }
        }
    }
    // System back asks first when there is something to lose; after sending it simply closes.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.sent == null,
        onBackCompleted = { viewModel.onAction(NewMemoAction.Back) },
    )

    NewMemoScreen(
        state = state,
        onAction = viewModel::onAction,
        scrollState = scrollState,
        fieldOffsets = fieldOffsets,
        onPickFromDevice = {
            scope.launch {
                when (val picked = picker.pickFiles()) {
                    is PickResult.Picked -> viewModel.onAction(NewMemoAction.DeviceFilesPicked(picked.files))
                    PickResult.Unavailable -> snackbar.showSnackbar(pickerUnavailable)
                    PickResult.Cancelled -> Unit
                }
            }
        },
        snackbar = snackbar,
        onViewSent = { memoId ->
            navigator.back()
            navigator.navigate(MemoDetail(memoId))
        },
        onDone = navigator::back,
    )
}
