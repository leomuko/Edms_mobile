package com.edmsplus.mobile.feature.messages.chat.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.messages.chat.ChatAction
import com.edmsplus.mobile.feature.messages.chat.ChatUiState
import com.edmsplus.mobile.feature.messages.chat.ComposerMode
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_cancel_edit
import com.edmsplus.mobile.feature.messages.resources.msg_cancel_reply
import com.edmsplus.mobile.feature.messages.resources.msg_composer_hint
import com.edmsplus.mobile.feature.messages.resources.msg_editing
import com.edmsplus.mobile.feature.messages.resources.msg_replying_to
import com.edmsplus.mobile.feature.messages.resources.msg_save_edit
import com.edmsplus.mobile.feature.messages.resources.msg_send
import org.jetbrains.compose.resources.stringResource

private const val MAX_LINES = 5

@Composable
internal fun Composer(state: ChatUiState, onAction: (ChatAction) -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    val mode = state.mode
    LaunchedEffect(mode) {
        if (mode != ComposerMode.New) focus.requestFocus()
    }
    Column(modifier.fillMaxWidth()) {
        EdmsDivider()
        when (mode) {
            ComposerMode.New -> Unit
            is ComposerMode.Reply -> ContextBar(
                title = stringResource(Res.string.msg_replying_to, mode.senderName),
                text = mode.text,
                cancelDescription = stringResource(Res.string.msg_cancel_reply),
                onAction = onAction,
            )
            is ComposerMode.Edit -> ContextBar(
                title = stringResource(Res.string.msg_editing),
                text = mode.original,
                cancelDescription = stringResource(Res.string.msg_cancel_edit),
                onAction = onAction,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.md, vertical = EdmsTheme.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
            verticalAlignment = Alignment.Bottom,
        ) {
            EdmsTextField(
                value = state.draft,
                onValueChange = { onAction(ChatAction.DraftChanged(it)) },
                modifier = Modifier.weight(1f),
                placeholder = stringResource(Res.string.msg_composer_hint),
                singleLine = false,
                maxLines = MAX_LINES,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                focusRequester = focus,
            )
            val editing = mode is ComposerMode.Edit
            EdmsIconButton(
                icon = if (editing) EdmsIcons.Check else EdmsIcons.Send,
                contentDescription = stringResource(if (editing) Res.string.msg_save_edit else Res.string.msg_send),
                onClick = { onAction(ChatAction.Send) },
                enabled = state.canSend,
                filled = true,
            )
        }
    }
}

@Composable
private fun ContextBar(title: String, text: String, cancelDescription: String, onAction: (ChatAction) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = EdmsTheme.spacing.lg, end = EdmsTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = EdmsTheme.typography.label, color = EdmsTheme.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        EdmsIconButton(EdmsIcons.X, cancelDescription, onClick = { onAction(ChatAction.CancelComposerMode) })
    }
}
