package com.edmsplus.mobile.feature.inbox.memos.list

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_marked_read
import com.edmsplus.mobile.feature.inbox.resources.inbox_marked_unread
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun MemoListRoute(
    initialChip: MemoChip,
    snackbar: SnackbarHostState,
    onOpenMemo: (String) -> Unit,
    onOpenDraft: (String) -> Unit,
    modifier: Modifier = Modifier,
    tabs: @Composable () -> Unit = {},
) {
    val viewModel = koinViewModel<MemoListViewModel>(parameters = { parametersOf(initialChip) })
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    CollectEffects(viewModel.effects) { effect ->
        val text = when (effect) {
            is MemoListEffect.MarkedRead ->
                getString(if (effect.read) Res.string.inbox_marked_read else Res.string.inbox_marked_unread)
            is MemoListEffect.Failed -> getString(effect.error.messageRes)
        }
        scope.launch { snackbar.showSnackbar(text) }
    }
    MemoListScreen(state, viewModel::onAction, onOpenMemo, onOpenDraft, modifier, tabs)
}
