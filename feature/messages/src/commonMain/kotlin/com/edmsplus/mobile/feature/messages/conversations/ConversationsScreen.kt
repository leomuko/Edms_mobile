package com.edmsplus.mobile.feature.messages.conversations

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsFab
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSearchField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_clear_search
import com.edmsplus.mobile.feature.messages.resources.msg_empty_message
import com.edmsplus.mobile.feature.messages.resources.msg_empty_search_message
import com.edmsplus.mobile.feature.messages.resources.msg_empty_search_title
import com.edmsplus.mobile.feature.messages.resources.msg_empty_title
import com.edmsplus.mobile.feature.messages.resources.msg_new_group
import com.edmsplus.mobile.feature.messages.resources.msg_new_message
import com.edmsplus.mobile.feature.messages.resources.msg_search
import com.edmsplus.mobile.feature.messages.resources.msg_title
import org.jetbrains.compose.resources.stringResource

/** Room for the floating button, so it never covers the last row. */
private val FabClearance = 88.dp

@Composable
fun ConversationsScreen(
    state: ConversationsUiState,
    onAction: (ConversationsAction) -> Unit,
    onBack: () -> Unit,
    onOpen: (ConversationId) -> Unit,
    onNewMessage: () -> Unit,
    onNewGroup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatter = remember { RelativeDateFormatter() }
    EdmsScaffold(
        modifier = modifier,
        topBar = {
            EdmsTopBar(
                title = stringResource(Res.string.msg_title),
                onBack = onBack,
                actions = { EdmsIconButton(EdmsIcons.Users, stringResource(Res.string.msg_new_group), onNewGroup) },
            )
        },
        floatingActionButton = {
            EdmsFab(stringResource(Res.string.msg_new_message), EdmsIcons.SquarePen, onNewMessage)
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            EdmsSearchField(
                value = state.query,
                onValueChange = { onAction(ConversationsAction.QueryChanged(it)) },
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm),
                placeholder = stringResource(Res.string.msg_search),
            )
            StateHost(
                state = state.content,
                onRetry = { onAction(ConversationsAction.Retry) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                emptyWhen = { it.isEmpty() },
                empty = { EmptyConversations(state.query, onAction) },
            ) { list ->
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = FabClearance)) {
                    items(list, key = { it.id.value }) { conversation ->
                        ConversationRow(conversation, formatter, onClick = { onOpen(conversation.id) })
                        EdmsDivider(Modifier.padding(horizontal = EdmsTheme.spacing.lg))
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyConversations(query: String, onAction: (ConversationsAction) -> Unit) {
    if (query.isNotBlank()) {
        EmptyState(
            title = stringResource(Res.string.msg_empty_search_title),
            message = stringResource(Res.string.msg_empty_search_message),
            icon = EdmsIcons.Search,
            actionLabel = stringResource(Res.string.msg_clear_search),
            onAction = { onAction(ConversationsAction.QueryChanged("")) },
        )
    } else {
        EmptyState(
            title = stringResource(Res.string.msg_empty_title),
            message = stringResource(Res.string.msg_empty_message),
            icon = EdmsIcons.MessageSquare,
        )
    }
}
