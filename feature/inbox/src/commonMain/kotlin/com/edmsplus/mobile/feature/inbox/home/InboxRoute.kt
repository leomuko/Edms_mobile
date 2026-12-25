package com.edmsplus.mobile.feature.inbox.home

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.CircularDetail
import com.edmsplus.mobile.core.navigation.Conversations
import com.edmsplus.mobile.core.navigation.InboxFilter
import com.edmsplus.mobile.core.navigation.InboxRoot
import com.edmsplus.mobile.core.navigation.InboxSegment
import com.edmsplus.mobile.core.navigation.LetterDetail
import com.edmsplus.mobile.core.navigation.MemoDetail
import com.edmsplus.mobile.core.navigation.NewMemo
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.inbox.circulars.CircularListRoute
import com.edmsplus.mobile.feature.inbox.circulars.toCircularFilter
import com.edmsplus.mobile.feature.inbox.common.InboxNotice
import com.edmsplus.mobile.feature.inbox.common.InboxNotices
import com.edmsplus.mobile.feature.inbox.letters.LetterListRoute
import com.edmsplus.mobile.feature.inbox.letters.toLetterFilter
import com.edmsplus.mobile.feature.inbox.memos.list.MemoChip
import com.edmsplus.mobile.feature.inbox.memos.list.MemoListRoute
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_draft_saved
import com.edmsplus.mobile.feature.inbox.resources.inbox_marked_unread
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun InboxRoute(root: InboxRoot, navigator: AppNavigator) {
    val viewModel = koinViewModel<InboxViewModel>(parameters = { parametersOf(root) })
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectNotices(snackbar)
    InboxScreen(
        state = state,
        snackbar = snackbar,
        onAction = viewModel::onAction,
        onNewMemo = { navigator.navigate(NewMemo()) },
        onOpenMessages = { navigator.navigate(Conversations) },
    ) { tabs ->
        // The filter from Home only applies to the segment it was meant for.
        val filter = if (state.segment == root.segment) root.filter else InboxFilter.Default
        when (state.segment) {
            InboxSegment.Memos -> MemoListRoute(
                initialChip = MemoChip.from(filter),
                snackbar = snackbar,
                tabs = tabs,
                onOpenMemo = { navigator.navigate(MemoDetail(it)) },
                onOpenDraft = { navigator.navigate(NewMemo(draftId = it)) },
            )
            InboxSegment.Letters -> LetterListRoute(
                initialFilter = filter.toLetterFilter(),
                snackbar = snackbar,
                tabs = tabs,
                onOpenLetter = { navigator.navigate(LetterDetail(it)) },
            )
            InboxSegment.Circulars -> CircularListRoute(
                initialFilter = filter.toCircularFilter(),
                tabs = tabs,
                onOpenCircular = { navigator.navigate(CircularDetail(it)) },
            )
        }
    }
}

@Composable
private fun CollectNotices(snackbar: SnackbarHostState) {
    val notices = koinInject<InboxNotices>()
    val scope = rememberCoroutineScope()
    CollectEffects(notices.notices) { notice ->
        val text = getString(
            when (notice) {
                InboxNotice.MarkedUnread -> Res.string.inbox_marked_unread
                InboxNotice.DraftSaved -> Res.string.inbox_draft_saved
            },
        )
        scope.launch { snackbar.showSnackbar(text) }
    }
}
