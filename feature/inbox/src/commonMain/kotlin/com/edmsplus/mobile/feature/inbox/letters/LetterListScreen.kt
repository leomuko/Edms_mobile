package com.edmsplus.mobile.feature.inbox.letters

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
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
import com.edmsplus.mobile.core.designsystem.components.ChipItem
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsSearchField
import com.edmsplus.mobile.core.designsystem.components.FilterChipRow
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.SwipeToggleRow
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.communications.Letter
import com.edmsplus.mobile.core.domain.communications.LetterDirection
import com.edmsplus.mobile.core.domain.communications.LetterFilter
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.inbox.common.EmptyText
import com.edmsplus.mobile.feature.inbox.common.ListEmpty
import com.edmsplus.mobile.feature.inbox.common.ListPage
import com.edmsplus.mobile.feature.inbox.common.NeededAction
import com.edmsplus.mobile.feature.inbox.common.RowFlags
import com.edmsplus.mobile.feature.inbox.common.UnreadDot
import com.edmsplus.mobile.feature.inbox.common.stateItem
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_acknowledge_requested
import com.edmsplus.mobile.feature.inbox.resources.inbox_chip_in_tray
import com.edmsplus.mobile.feature.inbox.resources.inbox_chip_out_tray
import com.edmsplus.mobile.feature.inbox.resources.inbox_chip_unread
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_letters_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_letters_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_letters_unread_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_out_tray_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_search_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_search_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_unread_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_letter_expired
import com.edmsplus.mobile.feature.inbox.resources.inbox_letter_expires
import com.edmsplus.mobile.feature.inbox.resources.inbox_letter_from
import com.edmsplus.mobile.feature.inbox.resources.inbox_letter_to
import com.edmsplus.mobile.feature.inbox.resources.inbox_mark_read
import com.edmsplus.mobile.feature.inbox.resources.inbox_mark_unread
import com.edmsplus.mobile.feature.inbox.resources.inbox_marked_read
import com.edmsplus.mobile.feature.inbox.resources.inbox_marked_unread
import com.edmsplus.mobile.feature.inbox.resources.inbox_search_letters
import com.edmsplus.mobile.feature.inbox.resources.inbox_unread_state
import kotlin.time.Instant
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun LetterListRoute(
    initialFilter: LetterFilter,
    snackbar: SnackbarHostState,
    onOpenLetter: (String) -> Unit,
    modifier: Modifier = Modifier,
    tabs: @Composable () -> Unit = {},
) {
    val viewModel = koinViewModel<LetterListViewModel>(parameters = { parametersOf(initialFilter) })
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    CollectEffects(viewModel.effects) { effect ->
        val text = when (effect) {
            is LetterListEffect.MarkedRead ->
                getString(if (effect.read) Res.string.inbox_marked_read else Res.string.inbox_marked_unread)
            is LetterListEffect.Failed -> getString(effect.error.messageRes)
        }
        scope.launch { snackbar.showSnackbar(text) }
    }
    LetterListScreen(state, viewModel::onAction, onOpenLetter, modifier, tabs)
}

@Composable
internal fun LetterListScreen(
    state: LetterListUiState,
    onAction: (LetterListAction) -> Unit,
    onOpenLetter: (String) -> Unit,
    modifier: Modifier = Modifier,
    tabs: @Composable () -> Unit = {},
) {
    val dates = remember { RelativeDateFormatter() }
    val chips = listOf(
        ChipItem(LetterFilter.IN_TRAY.name, stringResource(Res.string.inbox_chip_in_tray)),
        ChipItem(LetterFilter.UNREAD.name, stringResource(Res.string.inbox_chip_unread), state.counts.unread.takeIf { it > 0 }),
        ChipItem(LetterFilter.OUT_TRAY.name, stringResource(Res.string.inbox_chip_out_tray)),
    )
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val letters = state.letters.contentOrNull().orEmpty()
    ListPage(
        listState = listState,
        modifier = modifier,
        toolbar = {
            tabs()
            EdmsSearchField(
                value = state.query,
                onValueChange = { onAction(LetterListAction.QueryChanged(it)) },
                placeholder = stringResource(Res.string.inbox_search_letters),
                modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
            )
            FilterChipRow(
                items = chips,
                selectedId = state.filter.name,
                onSelect = {
                    onAction(LetterListAction.SelectFilter(LetterFilter.valueOf(it)))
                    scope.launch { listState.scrollToItem(0) }
                },
            )
        },
    ) { pinned ->
        if (letters.isEmpty()) {
            stateItem(
                pinned = pinned,
                state = state.letters,
                onRetry = { onAction(LetterListAction.Retry) },
                emptyWhen = { it.isEmpty() },
                empty = { LetterListEmpty(state) },
            )
        } else {
            items(letters, key = { it.id.value }) { letter ->
                LetterRow(letter, state.now, dates, onClick = { onOpenLetter(letter.id.value) }, onToggleRead = {
                    onAction(LetterListAction.ToggleRead(letter.id))
                })
                EdmsDivider()
            }
        }
    }
}

@Composable
private fun LetterListEmpty(state: LetterListUiState) {
    if (state.query.isNotBlank()) {
        ListEmpty(stringResource(Res.string.inbox_empty_search_title), stringResource(Res.string.inbox_empty_search_message))
    } else {
        val text = letterEmptyText(state.filter)
        ListEmpty(stringResource(text.title), stringResource(text.message))
    }
}

internal fun letterEmptyText(filter: LetterFilter): EmptyText = when (filter) {
    LetterFilter.UNREAD -> EmptyText(Res.string.inbox_empty_unread_title, Res.string.inbox_empty_letters_unread_message)
    LetterFilter.OUT_TRAY -> EmptyText(Res.string.inbox_empty_letters_title, Res.string.inbox_empty_out_tray_message)
    else -> EmptyText(Res.string.inbox_empty_letters_title, Res.string.inbox_empty_letters_message)
}

@Composable
private fun LetterRow(letter: Letter, now: Instant, dates: RelativeDateFormatter, onClick: () -> Unit, onToggleRead: () -> Unit) {
    // Out-tray letters have no read state, so there is nothing to swipe.
    if (letter.direction == LetterDirection.OUT_TRAY) {
        LetterRowContent(letter, now, dates, onClick)
    } else {
        SwipeToggleRow(
            actionLabel = stringResource(if (letter.isUnread) Res.string.inbox_mark_read else Res.string.inbox_mark_unread),
            actionIcon = if (letter.isUnread) EdmsIcons.MailOpen else EdmsIcons.Mail,
            onToggle = onToggleRead,
        ) { LetterRowContent(letter, now, dates, onClick) }
    }
}

@Composable
private fun LetterRowContent(letter: Letter, now: Instant, dates: RelativeDateFormatter, onClick: () -> Unit) {
    val colors = EdmsTheme.colors
    val unread = letter.isUnread
    val unreadText = stringResource(Res.string.inbox_unread_state)
    val party = if (letter.direction == LetterDirection.IN_TRAY) {
        stringResource(Res.string.inbox_letter_from, letter.from.name)
    } else {
        stringResource(Res.string.inbox_letter_to, letter.to.name)
    }
    val expiry = letter.expiresAt?.let { expiresAt ->
        stringResource(
            if (expiresAt < now) Res.string.inbox_letter_expired else Res.string.inbox_letter_expires,
            DateText.date(expiresAt),
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { if (unread) stateDescription = unreadText }
            .padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        IconTile(EdmsIcons.Mail)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
            Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                Text(
                    party,
                    style = EdmsTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(dates.format(letter.sentAt), style = EdmsTheme.typography.label, color = colors.textMuted, maxLines = 1)
                if (unread) UnreadDot()
            }
            Text(
                letter.subject,
                style = EdmsTheme.typography.body.copy(fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal),
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(letter.reference, style = EdmsTheme.typography.label, color = colors.textMuted, maxLines = 1)
            RowFlags(
                hasAttachments = letter.attachments.isNotEmpty(),
                needed = if (letter.needsAction) NeededAction(stringResource(Res.string.inbox_acknowledge_requested), Tone.Warning) else null,
                extra = expiry,
            )
        }
    }
}
