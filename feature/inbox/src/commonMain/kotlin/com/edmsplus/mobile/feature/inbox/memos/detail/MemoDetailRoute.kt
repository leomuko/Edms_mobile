package com.edmsplus.mobile.feature.inbox.memos.detail

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.MemoDetail
import com.edmsplus.mobile.core.navigation.Preview
import com.edmsplus.mobile.core.navigation.TaskEdit
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.inbox.common.InboxNotice
import com.edmsplus.mobile.feature.inbox.common.InboxNotices
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_done_acknowledged
import com.edmsplus.mobile.feature.inbox.resources.inbox_done_comment
import com.edmsplus.mobile.feature.inbox.resources.inbox_done_responded
import com.edmsplus.mobile.feature.inbox.resources.inbox_marked_unread
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun MemoDetailRoute(key: MemoDetail, navigator: AppNavigator) {
    val viewModel = koinViewModel<MemoDetailViewModel>(parameters = { parametersOf(key.memoId) })
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notices = koinInject<InboxNotices>()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            // This screen is closing, so the Inbox shows the message.
            is MemoDetailEffect.Completed -> if (effect.what == Completion.MarkedUnread) {
                notices.post(InboxNotice.MarkedUnread)
            } else {
                val text = getString(
                    when (effect.what) {
                        Completion.Acknowledged -> Res.string.inbox_done_acknowledged
                        Completion.Responded -> Res.string.inbox_done_responded
                        Completion.CommentAdded -> Res.string.inbox_done_comment
                        Completion.MarkedUnread -> Res.string.inbox_marked_unread
                    },
                )
                scope.launch { snackbar.showSnackbar(text) }
            }
            is MemoDetailEffect.Failed -> {
                val text = getString(effect.error.messageRes)
                scope.launch { snackbar.showSnackbar(text) }
            }
            MemoDetailEffect.Leave -> navigator.back()
        }
    }
    val navigation = remember(navigator) {
        MemoDetailNavigation(
            back = navigator::back,
            openAttachment = { navigator.navigate(Preview(it.fileId.value)) },
            viewPdf = { navigator.navigate(Preview(it.pdfFileId.value)) },
            createTask = { navigator.navigate(TaskEdit(fromMemoId = it.id.value)) },
        )
    }
    MemoDetailScreen(state, viewModel::onAction, navigation, snackbar)
}
