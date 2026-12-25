package com.edmsplus.mobile.feature.inbox.memos.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ChipItem
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsSearchField
import com.edmsplus.mobile.core.designsystem.components.FilterChipRow
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.ProgressBar
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.communications.MemoDraft
import com.edmsplus.mobile.core.domain.communications.MemoPage
import com.edmsplus.mobile.feature.inbox.common.ListEmpty
import com.edmsplus.mobile.feature.inbox.common.ListPage
import com.edmsplus.mobile.feature.inbox.common.LoadMoreEffect
import com.edmsplus.mobile.feature.inbox.common.stateItem
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_chip_drafts
import com.edmsplus.mobile.feature.inbox.resources.inbox_chip_inbox
import com.edmsplus.mobile.feature.inbox.resources.inbox_chip_needs_action
import com.edmsplus.mobile.feature.inbox.resources.inbox_chip_sent
import com.edmsplus.mobile.feature.inbox.resources.inbox_chip_unread
import com.edmsplus.mobile.feature.inbox.resources.inbox_draft_no_recipients
import com.edmsplus.mobile.feature.inbox.resources.inbox_draft_no_subject
import com.edmsplus.mobile.feature.inbox.resources.inbox_draft_recipients
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_drafts_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_drafts_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_inbox_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_inbox_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_needs_action_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_needs_action_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_search_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_search_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_sent_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_sent_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_unread_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_unread_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_loading_more
import com.edmsplus.mobile.feature.inbox.resources.inbox_search_memos
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Space under the last row so the floating "New memo" button never covers it. */
private val FabClearance = 88.dp

@Composable
internal fun MemoListScreen(
    state: MemoListUiState,
    onAction: (MemoListAction) -> Unit,
    onOpenMemo: (String) -> Unit,
    onOpenDraft: (String) -> Unit,
    modifier: Modifier = Modifier,
    tabs: @Composable () -> Unit = {},
) {
    val dates = remember { RelativeDateFormatter() }
    val chips = listOf(
        ChipItem(MemoChip.Inbox.name, stringResource(Res.string.inbox_chip_inbox)),
        ChipItem(MemoChip.Unread.name, stringResource(Res.string.inbox_chip_unread), state.counts.unread.takeIf { it > 0 }),
        ChipItem(MemoChip.NeedsAction.name, stringResource(Res.string.inbox_chip_needs_action), state.counts.needsAction.takeIf { it > 0 }),
        ChipItem(MemoChip.Sent.name, stringResource(Res.string.inbox_chip_sent)),
        ChipItem(MemoChip.Drafts.name, stringResource(Res.string.inbox_chip_drafts), state.counts.drafts.takeIf { it > 0 }),
    )
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val drafts = state.chip == MemoChip.Drafts
    val page = state.memos.contentOrNull()?.takeIf { !drafts && it.items.isNotEmpty() }
    val query = state.query.trim()
    val shownDrafts = state.drafts.contentOrNull()?.takeIf { drafts }?.matching(query).orEmpty()
    LoadMoreEffect(listState, enabled = page?.hasMore == true, onLoadMore = { onAction(MemoListAction.LoadMore) })
    ListPage(
        listState = listState,
        modifier = modifier,
        bottomPadding = FabClearance,
        toolbar = {
            tabs()
            EdmsSearchField(
                value = state.query,
                onValueChange = { onAction(MemoListAction.QueryChanged(it)) },
                placeholder = stringResource(Res.string.inbox_search_memos),
                modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
            )
            FilterChipRow(
                items = chips,
                selectedId = state.chip.name,
                onSelect = { id ->
                    onAction(MemoListAction.SelectChip(MemoChip.valueOf(id)))
                    // A new filter starts at the top.
                    scope.launch { listState.scrollToItem(0) }
                },
            )
        },
    ) { pinned ->
        when {
            drafts && shownDrafts.isNotEmpty() -> items(shownDrafts, key = { it.id.value }) { draft ->
                DraftRow(draft, dates, onClick = { onOpenDraft(draft.id.value) })
                EdmsDivider()
            }
            drafts -> stateItem(
                pinned = pinned,
                state = state.drafts,
                onRetry = { onAction(MemoListAction.Retry) },
                emptyWhen = { it.matching(query).isEmpty() },
                empty = { MemoListEmpty(state) },
            )
            page != null -> memoRows(page, state, dates, onAction, onOpenMemo)
            else -> stateItem(
                pinned = pinned,
                state = state.memos,
                onRetry = { onAction(MemoListAction.Retry) },
                emptyWhen = { it.items.isEmpty() },
                empty = { MemoListEmpty(state) },
            )
        }
    }
}

private fun LazyListScope.memoRows(
    page: MemoPage,
    state: MemoListUiState,
    dates: RelativeDateFormatter,
    onAction: (MemoListAction) -> Unit,
    onOpenMemo: (String) -> Unit,
) {
    items(page.items, key = { it.id.value }) { memo ->
        MemoRow(
            memo = memo,
            now = state.now,
            dates = dates,
            onClick = { onOpenMemo(memo.id.value) },
            onToggleRead = { onAction(MemoListAction.ToggleRead(memo.id)) },
        )
        EdmsDivider()
    }
    if (state.loadingMore) {
        item(key = "loading-more") {
            val label = stringResource(Res.string.inbox_loading_more)
            Box(
                Modifier.fillMaxWidth().padding(EdmsTheme.spacing.lg).semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                ProgressBar(progress = null, modifier = Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.xl))
            }
        }
    }
}

@Composable
private fun MemoListEmpty(state: MemoListUiState) {
    if (state.query.isNotBlank()) {
        ListEmpty(stringResource(Res.string.inbox_empty_search_title), stringResource(Res.string.inbox_empty_search_message))
    } else {
        val (title, message) = emptyTextFor(state.chip)
        ListEmpty(title, message)
    }
}

private fun List<MemoDraft>.matching(query: String): List<MemoDraft> =
    if (query.isEmpty()) this else filter { it.subject.contains(query, ignoreCase = true) || it.message.contains(query, ignoreCase = true) }

@Composable
private fun DraftRow(draft: MemoDraft, dates: RelativeDateFormatter, onClick: () -> Unit) {
    val recipients = draft.toPeople.size + draft.toDepartments.size + draft.cc.size
    ListRow(
        title = draft.subject.ifBlank { stringResource(Res.string.inbox_draft_no_subject) },
        subtitle = if (recipients == 0) {
            stringResource(Res.string.inbox_draft_no_recipients)
        } else {
            pluralStringResource(Res.plurals.inbox_draft_recipients, recipients, recipients)
        },
        meta = draft.updatedAt?.let(dates::format),
        leading = { IconTile(EdmsIcons.FilePen) },
        onClick = onClick,
        titleStrong = true,
    )
}

@Composable
private fun emptyTextFor(chip: MemoChip): Pair<String, String> = when (chip) {
    MemoChip.Inbox -> stringResource(Res.string.inbox_empty_inbox_title) to stringResource(Res.string.inbox_empty_inbox_message)
    MemoChip.Unread -> stringResource(Res.string.inbox_empty_unread_title) to stringResource(Res.string.inbox_empty_unread_message)
    MemoChip.NeedsAction ->
        stringResource(Res.string.inbox_empty_needs_action_title) to stringResource(Res.string.inbox_empty_needs_action_message)
    MemoChip.Sent -> stringResource(Res.string.inbox_empty_sent_title) to stringResource(Res.string.inbox_empty_sent_message)
    MemoChip.Drafts -> stringResource(Res.string.inbox_empty_drafts_title) to stringResource(Res.string.inbox_empty_drafts_message)
}
