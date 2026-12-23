package com.edmsplus.mobile.feature.inbox.memos.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTextArea
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.MenuAction
import com.edmsplus.mobile.core.designsystem.components.OverflowMenu
import com.edmsplus.mobile.core.designsystem.components.SegmentedTab
import com.edmsplus.mobile.core.designsystem.components.SegmentedTabs
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.aboveKeyboard
import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_acknowledge
import com.edmsplus.mobile.feature.inbox.resources.inbox_mark_unread
import com.edmsplus.mobile.feature.inbox.resources.inbox_memo_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_menu_pdf
import com.edmsplus.mobile.feature.inbox.resources.inbox_menu_task
import com.edmsplus.mobile.feature.inbox.resources.inbox_response_hint
import com.edmsplus.mobile.feature.inbox.resources.inbox_response_required
import com.edmsplus.mobile.feature.inbox.resources.inbox_response_send
import com.edmsplus.mobile.feature.inbox.resources.inbox_response_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_tab_memo
import com.edmsplus.mobile.feature.inbox.resources.inbox_tab_recipients
import com.edmsplus.mobile.feature.inbox.resources.inbox_write_response
import org.jetbrains.compose.resources.stringResource

internal class MemoDetailNavigation(
    val back: () -> Unit,
    val openAttachment: (Attachment) -> Unit,
    val viewPdf: (Memo) -> Unit,
    val createTask: (Memo) -> Unit,
)

@Composable
internal fun MemoDetailScreen(
    state: MemoDetailUiState,
    onAction: (MemoDetailAction) -> Unit,
    navigation: MemoDetailNavigation,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val dates = remember { RelativeDateFormatter() }
    val memo = (state.memo as? LoadState.Content)?.value
    EdmsScaffold(
        modifier = modifier,
        topBar = {
            EdmsTopBar(title = stringResource(Res.string.inbox_memo_title), onBack = navigation.back) {
                if (memo != null) OverflowMenu(menuActions(memo, state, onAction, navigation))
            }
        },
        // Whatever the user still owes stays pinned here until it is done, so it cannot be scrolled away.
        bottomBar = { RequiredActionBar(state, onAction) },
        snackbarHost = { EdmsSnackbarHost(snackbar) },
    ) { padding ->
        StateHost(
            state = state.memo,
            onRetry = { onAction(MemoDetailAction.Retry) },
            // Keeps the comment box above the keyboard, with or without a pinned action.
            modifier = Modifier.aboveKeyboard(padding).fillMaxSize(),
            skeleton = { DetailSkeleton() },
        ) { loaded ->
            Column(modifier = Modifier.fillMaxSize()) {
                if (state.hasRecipientsTab) {
                    SegmentedTabs(
                        tabs = listOf(SegmentedTab(stringResource(Res.string.inbox_tab_memo)), SegmentedTab(stringResource(Res.string.inbox_tab_recipients), loaded.recipients.size)),
                        selectedIndex = state.tab.ordinal,
                        onSelect = { onAction(MemoDetailAction.SelectTab(MemoDetailTab.entries[it])) },
                        modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm),
                    )
                }
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    if (state.tab == MemoDetailTab.Recipients && state.hasRecipientsTab) {
                        MemoRecipients(loaded.recipients)
                    } else {
                        Column(Modifier.padding(EdmsTheme.spacing.lg)) {
                            MemoDocument(loaded, state, dates, onAction, navigation.openAttachment)
                        }
                    }
                }
            }
        }
    }
    state.responseSheet?.let { sheet ->
        ResponseSheet(sheet, sending = state.pending == MemoPending.Responding, onAction = onAction)
    }
}

@Composable
private fun menuActions(
    memo: Memo,
    state: MemoDetailUiState,
    onAction: (MemoDetailAction) -> Unit,
    navigation: MemoDetailNavigation,
): List<MenuAction> = buildList {
    add(MenuAction(stringResource(Res.string.inbox_menu_pdf), { navigation.viewPdf(memo) }, EdmsIcons.FileText))
    if (state.canMarkUnread) add(MenuAction(stringResource(Res.string.inbox_mark_unread), { onAction(MemoDetailAction.MarkUnread) }, EdmsIcons.Mail))
    add(MenuAction(stringResource(Res.string.inbox_menu_task), { navigation.createTask(memo) }, EdmsIcons.ClipboardList))
}

@Composable
private fun RequiredActionBar(state: MemoDetailUiState, onAction: (MemoDetailAction) -> Unit) {
    val action = state.requiredAction ?: return
    BottomActionBar {
        when (action) {
            RequiredAction.Acknowledge -> EdmsButton(
                text = stringResource(Res.string.inbox_acknowledge),
                onClick = { onAction(MemoDetailAction.Acknowledge) },
                modifier = Modifier.weight(1f),
                loading = state.pending == MemoPending.Acknowledging,
                leadingIcon = EdmsIcons.Check,
            )
            RequiredAction.Reply -> EdmsButton(
                text = stringResource(Res.string.inbox_write_response),
                onClick = { onAction(MemoDetailAction.OpenResponse) },
                modifier = Modifier.weight(1f),
                leadingIcon = EdmsIcons.Reply,
            )
        }
    }
}

@Composable
private fun ResponseSheet(sheet: ResponseSheetState, sending: Boolean, onAction: (MemoDetailAction) -> Unit) {
    EdmsBottomSheet(
        onDismiss = { onAction(MemoDetailAction.DismissResponse) },
        title = stringResource(Res.string.inbox_response_title),
        icon = EdmsIcons.Reply,
    ) {
        EdmsTextArea(
            value = sheet.text,
            onValueChange = { onAction(MemoDetailAction.ResponseChanged(it)) },
            placeholder = stringResource(Res.string.inbox_response_hint),
            error = if (sheet.showError) stringResource(Res.string.inbox_response_required) else null,
            enabled = !sending,
        )
        EdmsButton(
            text = stringResource(Res.string.inbox_response_send),
            onClick = { onAction(MemoDetailAction.SubmitResponse) },
            modifier = Modifier.fillMaxWidth(),
            loading = sending,
            leadingIcon = EdmsIcons.Send,
        )
    }
}
