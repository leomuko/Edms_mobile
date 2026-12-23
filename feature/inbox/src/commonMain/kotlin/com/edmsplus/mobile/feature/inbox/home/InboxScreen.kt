package com.edmsplus.mobile.feature.inbox.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.CountBadge
import com.edmsplus.mobile.core.designsystem.components.EdmsFab
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.SegmentedTab
import com.edmsplus.mobile.core.designsystem.components.SegmentedTabs
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.navigation.InboxSegment
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_messages
import com.edmsplus.mobile.feature.inbox.resources.inbox_messages_unread
import com.edmsplus.mobile.feature.inbox.resources.inbox_new_memo
import com.edmsplus.mobile.feature.inbox.resources.inbox_tab_circulars
import com.edmsplus.mobile.feature.inbox.resources.inbox_tab_letters
import com.edmsplus.mobile.feature.inbox.resources.inbox_tab_memos
import com.edmsplus.mobile.feature.inbox.resources.inbox_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The frame of the Inbox tab. [pane] is the list of the selected segment. */
@Composable
internal fun InboxScreen(
    state: InboxUiState,
    snackbar: SnackbarHostState,
    onAction: (InboxAction) -> Unit,
    onNewMemo: () -> Unit,
    onOpenMessages: () -> Unit,
    modifier: Modifier = Modifier,
    pane: @Composable (tabs: @Composable () -> Unit) -> Unit,
) {
    val messagesLabel = if (state.messagesUnread > 0) {
        pluralStringResource(Res.plurals.inbox_messages_unread, state.messagesUnread, state.messagesUnread)
    } else {
        stringResource(Res.string.inbox_messages)
    }
    val tabs = listOf(
        SegmentedTab(stringResource(Res.string.inbox_tab_memos), state.memosUnread.takeIf { it > 0 }),
        SegmentedTab(stringResource(Res.string.inbox_tab_letters), state.lettersUnread.takeIf { it > 0 }),
        SegmentedTab(stringResource(Res.string.inbox_tab_circulars), state.circularsUnread.takeIf { it > 0 }),
    )
    EdmsScaffold(
        modifier = modifier,
        topBar = {
            EdmsTopBar(title = stringResource(Res.string.inbox_title)) {
                Box {
                    EdmsIconButton(EdmsIcons.MessageCircle, messagesLabel, onClick = onOpenMessages)
                    CountBadge(state.messagesUnread, Modifier.align(Alignment.TopEnd).clearAndSetSemantics {})
                }
            }
        },
        floatingActionButton = {
            if (state.segment == InboxSegment.Memos && state.canCompose) {
                EdmsFab(stringResource(Res.string.inbox_new_memo), EdmsIcons.SquarePen, onClick = onNewMemo)
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            // The list places the segments, so they can scroll away with it on a short window.
            pane {
                SegmentedTabs(
                    tabs = tabs,
                    selectedIndex = state.segment.ordinal,
                    onSelect = { onAction(InboxAction.SelectSegment(InboxSegment.entries[it])) },
                    modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm),
                )
            }
        }
    }
}
