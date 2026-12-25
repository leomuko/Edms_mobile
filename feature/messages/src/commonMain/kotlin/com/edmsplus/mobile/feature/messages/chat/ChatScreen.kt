package com.edmsplus.mobile.feature.messages.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.messages.ConversationKind
import com.edmsplus.mobile.core.domain.messages.Message
import com.edmsplus.mobile.feature.messages.chat.components.Composer
import com.edmsplus.mobile.feature.messages.chat.components.MessageActionsSheet
import com.edmsplus.mobile.feature.messages.chat.components.MessageList
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_action_delete
import com.edmsplus.mobile.feature.messages.resources.msg_cancel
import com.edmsplus.mobile.feature.messages.resources.msg_chat_empty_message
import com.edmsplus.mobile.feature.messages.resources.msg_chat_empty_title
import com.edmsplus.mobile.feature.messages.resources.msg_chat_title
import com.edmsplus.mobile.feature.messages.resources.msg_delete_body
import com.edmsplus.mobile.feature.messages.resources.msg_delete_body_attachment
import com.edmsplus.mobile.feature.messages.resources.msg_delete_title
import com.edmsplus.mobile.feature.messages.resources.msg_info
import com.edmsplus.mobile.feature.messages.resources.msg_members
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val DELETE_QUOTE_LENGTH = 60

@Composable
fun ChatScreen(
    state: ChatUiState,
    onAction: (ChatAction) -> Unit,
    onBack: () -> Unit,
    onOpenInfo: () -> Unit,
    onOpenFile: (FileId) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val conversation = state.content.contentOrNull()?.conversation
    EdmsScaffold(
        modifier = modifier,
        topBar = {
            EdmsTopBar(
                title = conversation?.title ?: stringResource(Res.string.msg_chat_title),
                subtitle = conversation?.takeIf { it.kind == ConversationKind.GROUP }?.let {
                    pluralStringResource(Res.plurals.msg_members, it.members.size, it.members.size)
                },
                onBack = onBack,
                actions = {
                    if (conversation != null) {
                        EdmsIconButton(EdmsIcons.Info, stringResource(Res.string.msg_info), onOpenInfo)
                    }
                },
            )
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        // The scaffold has already applied the navigation bar, so imePadding only adds the keyboard's extra height.
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                StateHost(
                    state = state.content,
                    onRetry = { onAction(ChatAction.Reload) },
                    modifier = Modifier.fillMaxSize(),
                    skeleton = { ListSkeleton() },
                    emptyWhen = { it.messages.isEmpty() },
                    empty = {
                        EmptyState(
                            title = stringResource(Res.string.msg_chat_empty_title),
                            message = stringResource(Res.string.msg_chat_empty_message),
                            icon = EdmsIcons.MessageCircle,
                        )
                    },
                ) { content ->
                    MessageList(content, state, listState, onAction, onOpenFile)
                }
            }
            if (conversation != null) Composer(state, onAction)
        }
    }
    state.actionsMessage?.let { MessageActionsSheet(it, onAction) }
    state.deleteMessage?.let { DeleteDialog(it, onAction) }
}

@Composable
private fun DeleteDialog(message: Message, onAction: (ChatAction) -> Unit) {
    val quote = message.text.let { if (it.length > DELETE_QUOTE_LENGTH) it.take(DELETE_QUOTE_LENGTH).trimEnd() + "\u2026" else it }
    ConfirmDialog(
        title = stringResource(Res.string.msg_delete_title),
        message = if (quote.isBlank()) {
            stringResource(Res.string.msg_delete_body_attachment)
        } else {
            stringResource(Res.string.msg_delete_body, quote)
        },
        confirmLabel = stringResource(Res.string.msg_action_delete),
        onConfirm = { onAction(ChatAction.ConfirmDelete) },
        onDismiss = { onAction(ChatAction.DismissDelete) },
        dismissLabel = stringResource(Res.string.msg_cancel),
        destructive = true,
    )
}
