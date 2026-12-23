package com.edmsplus.mobile.feature.inbox.circulars

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.ChipItem
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsSearchField
import com.edmsplus.mobile.core.designsystem.components.FilterChipRow
import com.edmsplus.mobile.core.domain.communications.Circular
import com.edmsplus.mobile.core.domain.communications.CircularFilter
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.inbox.common.EmptyText
import com.edmsplus.mobile.feature.inbox.common.ListEmpty
import com.edmsplus.mobile.feature.inbox.common.ListPage
import com.edmsplus.mobile.feature.inbox.common.NeededAction
import com.edmsplus.mobile.feature.inbox.common.RowFlags
import com.edmsplus.mobile.feature.inbox.common.UnreadDot
import com.edmsplus.mobile.feature.inbox.common.stateItem
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_acknowledge_requested
import com.edmsplus.mobile.feature.inbox.resources.inbox_chip_all
import com.edmsplus.mobile.feature.inbox.resources.inbox_chip_needs_action
import com.edmsplus.mobile.feature.inbox.resources.inbox_chip_unread
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_circulars_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_circulars_needs_action_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_circulars_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_circulars_unread_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_needs_action_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_search_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_search_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_unread_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_search_circulars
import com.edmsplus.mobile.feature.inbox.resources.inbox_unread_state
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun CircularListRoute(
    initialFilter: CircularFilter,
    onOpenCircular: (String) -> Unit,
    modifier: Modifier = Modifier,
    tabs: @Composable () -> Unit = {},
) {
    val viewModel = koinViewModel<CircularListViewModel>(parameters = { parametersOf(initialFilter) })
    val state by viewModel.state.collectAsStateWithLifecycle()
    CircularListScreen(state, viewModel::onAction, onOpenCircular, modifier, tabs)
}

@Composable
internal fun CircularListScreen(
    state: CircularListUiState,
    onAction: (CircularListAction) -> Unit,
    onOpenCircular: (String) -> Unit,
    modifier: Modifier = Modifier,
    tabs: @Composable () -> Unit = {},
) {
    val dates = remember { RelativeDateFormatter() }
    val chips = listOf(
        ChipItem(CircularFilter.ALL.name, stringResource(Res.string.inbox_chip_all)),
        ChipItem(CircularFilter.UNREAD.name, stringResource(Res.string.inbox_chip_unread), state.counts.unread.takeIf { it > 0 }),
        ChipItem(CircularFilter.NEEDS_ACTION.name, stringResource(Res.string.inbox_chip_needs_action), state.counts.needsAction.takeIf { it > 0 }),
    )
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val circulars = state.circulars.contentOrNull().orEmpty()
    ListPage(
        listState = listState,
        modifier = modifier,
        toolbar = {
            tabs()
            EdmsSearchField(
                value = state.query,
                onValueChange = { onAction(CircularListAction.QueryChanged(it)) },
                placeholder = stringResource(Res.string.inbox_search_circulars),
                modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
            )
            FilterChipRow(
                items = chips,
                selectedId = state.filter.name,
                onSelect = {
                    onAction(CircularListAction.SelectFilter(CircularFilter.valueOf(it)))
                    scope.launch { listState.scrollToItem(0) }
                },
            )
        },
    ) { pinned ->
        if (circulars.isEmpty()) {
            stateItem(
                pinned = pinned,
                state = state.circulars,
                onRetry = { onAction(CircularListAction.Retry) },
                emptyWhen = { it.isEmpty() },
                empty = { CircularListEmpty(state) },
            )
        } else {
            items(circulars, key = { it.id.value }) { circular ->
                CircularRow(circular, dates, onClick = { onOpenCircular(circular.id.value) })
                EdmsDivider()
            }
        }
    }
}

@Composable
private fun CircularListEmpty(state: CircularListUiState) {
    if (state.query.isNotBlank()) {
        ListEmpty(stringResource(Res.string.inbox_empty_search_title), stringResource(Res.string.inbox_empty_search_message))
    } else {
        val text = circularEmptyText(state.filter)
        ListEmpty(stringResource(text.title), stringResource(text.message))
    }
}

internal fun circularEmptyText(filter: CircularFilter): EmptyText = when (filter) {
    CircularFilter.UNREAD -> EmptyText(Res.string.inbox_empty_unread_title, Res.string.inbox_empty_circulars_unread_message)
    CircularFilter.NEEDS_ACTION ->
        EmptyText(Res.string.inbox_empty_needs_action_title, Res.string.inbox_empty_circulars_needs_action_message)
    else -> EmptyText(Res.string.inbox_empty_circulars_title, Res.string.inbox_empty_circulars_message)
}

@Composable
private fun CircularRow(circular: Circular, dates: RelativeDateFormatter, onClick: () -> Unit) {
    val colors = EdmsTheme.colors
    val unread = circular.isUnread
    val unreadText = stringResource(Res.string.inbox_unread_state)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { if (unread) stateDescription = unreadText }
            .padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        Avatar(circular.sender.toUi())
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
            Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                Text(
                    "${circular.sender.name} · ${circular.sender.department}",
                    style = EdmsTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(dates.format(circular.sentAt), style = EdmsTheme.typography.label, color = colors.textMuted, maxLines = 1)
                if (unread) UnreadDot()
            }
            Text(
                circular.subject,
                style = EdmsTheme.typography.body.copy(fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal),
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(circular.preview, style = EdmsTheme.typography.bodySmall, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            RowFlags(
                hasAttachments = circular.attachments.isNotEmpty(),
                needed = if (circular.requiresAcknowledgement) {
                    // Once acknowledged the tag stays, but calm: it is information, not a task.
                    NeededAction(stringResource(Res.string.inbox_acknowledge_requested), if (circular.needsAction) Tone.Warning else Tone.Neutral)
                } else {
                    null
                },
            )
        }
    }
}
