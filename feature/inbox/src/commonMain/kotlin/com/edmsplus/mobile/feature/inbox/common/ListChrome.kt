package com.edmsplus.mobile.feature.inbox.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.isCompactHeight
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_has_attachments
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The wording of an empty list. */
internal data class EmptyText(val title: StringResource, val message: StringResource)

/** The small dot that marks an unread row. Colour is not the only signal: the row text is bold too. */
@Composable
internal fun UnreadDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(10.dp).clip(CircleShape).background(EdmsTheme.colors.primary),
    )
}

/** Lines under a row's subject: the tags, the attachment icon and what is needed. */
@Composable
internal fun RowFlags(
    flagged: (@Composable () -> Unit)? = null,
    hasAttachments: Boolean,
    needed: NeededAction?,
    modifier: Modifier = Modifier,
    extra: String? = null,
) {
    if (flagged == null && !hasAttachments && needed == null && extra == null) return
    // Wraps, so large text moves what is needed to its own line instead of cutting it off.
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        flagged?.invoke()
        if (hasAttachments) {
            Icon(
                EdmsIcons.Paperclip,
                contentDescription = stringResource(Res.string.inbox_has_attachments),
                tint = EdmsTheme.colors.textMuted,
                modifier = Modifier.size(16.dp),
            )
        }
        if (needed != null) StatusPill(needed.text, tone = needed.tone)
        if (extra != null) Text(extra, style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
    }
}

/** Calls [onLoadMore] once when the user scrolls within [threshold] rows of the end. */
@Composable
internal fun LoadMoreEffect(listState: LazyListState, enabled: Boolean, onLoadMore: () -> Unit, threshold: Int = 5) {
    val nearEnd by remember(listState, threshold) {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 1 - threshold
        }
    }
    LaunchedEffect(listState, enabled) {
        if (!enabled) return@LaunchedEffect
        snapshotFlow { nearEnd }.distinctUntilChanged().filter { it }.collect { onLoadMore() }
    }
}

@Composable
internal fun ListEmpty(title: String, message: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().padding(top = EdmsTheme.spacing.xxl)) {
        EmptyState(title = title, message = message, icon = EdmsIcons.Inbox)
    }
}

/**
 * A segment's list with the segments, search and chips as its first item. They stay pinned while the window is
 * tall; on a short one the empty sticky item after them pushes them off, so they scroll away.
 */
@Composable
internal fun ListPage(
    listState: LazyListState,
    toolbar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
    content: LazyListScope.(pinned: Boolean) -> Unit,
) {
    val pinned = !isCompactHeight()
    LazyColumn(modifier = modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = bottomPadding)) {
        stickyHeader(key = "toolbar") {
            Column(
                modifier = Modifier.fillMaxWidth().background(EdmsTheme.colors.background).padding(bottom = EdmsTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
            ) { toolbar() }
        }
        if (!pinned) stickyHeader(key = "toolbar-release") { Spacer(Modifier.fillMaxWidth()) }
        content(pinned)
    }
}

/** The skeleton, error or empty state, in the room under the toolbar. */
internal fun <T> LazyListScope.stateItem(
    pinned: Boolean,
    state: LoadState<T>,
    onRetry: () -> Unit,
    emptyWhen: (T) -> Boolean,
    empty: @Composable () -> Unit,
) {
    item(key = "state") {
        StateHost(
            state = state,
            onRetry = onRetry,
            modifier = Modifier.fillParentMaxHeight(if (pinned) 0.7f else 1f).fillMaxWidth(),
            emptyWhen = emptyWhen,
            empty = empty,
        ) {}
    }
}

