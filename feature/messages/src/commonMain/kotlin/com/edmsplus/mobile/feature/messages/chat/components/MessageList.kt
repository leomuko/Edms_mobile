package com.edmsplus.mobile.feature.messages.chat.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.messages.ConversationKind
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.feature.messages.chat.ChatAction
import com.edmsplus.mobile.feature.messages.chat.ChatContent
import com.edmsplus.mobile.feature.messages.chat.ChatDay
import com.edmsplus.mobile.feature.messages.chat.ChatItem
import com.edmsplus.mobile.feature.messages.chat.ChatUiState
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_new_count
import com.edmsplus.mobile.feature.messages.resources.msg_new_messages
import com.edmsplus.mobile.feature.messages.resources.msg_scroll_latest
import com.edmsplus.mobile.feature.messages.resources.msg_today
import com.edmsplus.mobile.feature.messages.resources.msg_yesterday
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** A few dp of drift still counts as being at the bottom. */
private val BottomSlack = 24.dp

/** Newest at the bottom: the list is laid out in reverse, so index 0 is the latest message. */
@Composable
internal fun MessageList(
    content: ChatContent,
    state: ChatUiState,
    listState: LazyListState,
    onAction: (ChatAction) -> Unit,
    onOpenFile: (FileId) -> Unit,
) {
    val newestFirst = remember(content.items) { content.items.asReversed() }
    val slack = with(LocalDensity.current) { BottomSlack.roundToPx() }
    val report by rememberUpdatedState(onAction)
    LaunchedEffect(listState, slack) {
        snapshotFlow { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset <= slack }
            .distinctUntilChanged()
            .collect { report(ChatAction.AtBottomChanged(it)) }
    }
    // The list keeps its place when a message is added, so follow it only if the user was already at the bottom.
    LaunchedEffect(content.messages.lastOrNull()?.id) {
        if (state.atBottom) listState.animateScrollToItem(0)
    }
    val isGroup = content.conversation.kind == ConversationKind.GROUP
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            reverseLayout = true,
            contentPadding = PaddingValues(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm),
        ) {
            items(newestFirst, key = { it.key }) { item ->
                when (item) {
                    is ChatItem.DaySeparator -> DayLabel(item)
                    is ChatItem.Bubble -> MessageBubble(item, isGroup, onAction, onOpenFile)
                }
            }
        }
        if (!state.atBottom) {
            JumpToLatest(state.unseenCount, listState, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun DayLabel(separator: ChatItem.DaySeparator) {
    val label = when (val day = separator.day) {
        ChatDay.Today -> stringResource(Res.string.msg_today)
        ChatDay.Yesterday -> stringResource(Res.string.msg_yesterday)
        is ChatDay.On -> DateText.date(day.date)
    }
    Text(
        label,
        Modifier.fillMaxWidth().padding(vertical = EdmsTheme.spacing.md).semantics { heading() },
        style = EdmsTheme.typography.label,
        color = EdmsTheme.colors.textMuted,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun JumpToLatest(unseen: Int, listState: LazyListState, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val jump: () -> Unit = { scope.launch { listState.animateScrollToItem(0) } }
    Box(modifier.padding(EdmsTheme.spacing.sm)) {
        if (unseen > 0) {
            val label = pluralStringResource(Res.plurals.msg_new_count, unseen, unseen)
            EdmsButton(
                text = "${stringResource(Res.string.msg_new_messages)} ($unseen)",
                onClick = jump,
                modifier = Modifier.semantics { contentDescription = label },
                leadingIcon = EdmsIcons.ArrowDown,
            )
        } else {
            EdmsIconButton(EdmsIcons.ArrowDown, stringResource(Res.string.msg_scroll_latest), jump, filled = true)
        }
    }
}
