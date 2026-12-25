package com.edmsplus.mobile.feature.workspacetools.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.AssistantMessageId
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.tools.AssistantLink
import com.edmsplus.mobile.core.domain.tools.AssistantMessage
import com.edmsplus.mobile.core.domain.tools.AssistantRole
import com.edmsplus.mobile.feature.workspacetools.resources.*
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun AssistantScreen(
    state: AssistantUiState,
    onAction: (AssistantAction) -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    EdmsScaffold(
        topBar = {
            EdmsTopBar(title = stringResource(Res.string.tools_assistant_title), onBack = onBack) {
                if (state.messages.isNotEmpty()) {
                    EdmsIconButton(
                        icon = EdmsIcons.SquarePen,
                        contentDescription = stringResource(Res.string.tools_assistant_new),
                        onClick = { onAction(AssistantAction.AskClear) },
                    )
                }
            }
        },
        bottomBar = { Composer(state, onAction) },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            InfoBanner(
                stringResource(Res.string.tools_assistant_demo),
                modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm),
            )
            if (state.messages.isEmpty() && state.pending == null) Suggestions(state, onAction) else Conversation(state, onAction)
        }
    }
    if (state.confirmingClear) {
        ConfirmDialog(
            title = stringResource(Res.string.tools_assistant_clear_title),
            message = stringResource(Res.string.tools_assistant_clear_message),
            confirmLabel = stringResource(Res.string.tools_assistant_clear),
            onConfirm = { onAction(AssistantAction.ConfirmClear) },
            onDismiss = { onAction(AssistantAction.CancelClear) },
        )
    }
}

@Composable
private fun Composer(state: AssistantUiState, onAction: (AssistantAction) -> Unit) {
    BottomActionBar(staysWithKeyboard = true) {
        EdmsTextField(
            value = state.input,
            onValueChange = { onAction(AssistantAction.InputChanged(it)) },
            modifier = Modifier.weight(1f),
            placeholder = stringResource(Res.string.tools_assistant_hint),
            singleLine = false,
            maxLines = 4,
        )
        if (state.asking) {
            EdmsButton(
                text = stringResource(Res.string.tools_assistant_stop),
                onClick = { onAction(AssistantAction.Stop) },
                style = ButtonStyle.Secondary,
            )
        } else {
            EdmsIconButton(
                icon = EdmsIcons.Send,
                contentDescription = stringResource(Res.string.tools_assistant_send),
                onClick = { onAction(AssistantAction.Send) },
                enabled = state.input.isNotBlank(),
                filled = true,
            )
        }
    }
}

@Composable
private fun Suggestions(state: AssistantUiState, onAction: (AssistantAction) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
    ) {
        item(key = "title") {
            Text(
                stringResource(Res.string.tools_assistant_empty),
                style = EdmsTheme.typography.heading,
                color = EdmsTheme.colors.text,
            )
            SectionHeader(stringResource(Res.string.tools_assistant_suggestions))
        }
        items(state.suggestions, key = { it }) { question ->
            EdmsCard(onClick = { onAction(AssistantAction.Ask(question)) }, modifier = Modifier.fillMaxWidth()) {
                Text(question, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)
            }
        }
    }
}

@Composable
private fun Conversation(state: AssistantUiState, onAction: (AssistantAction) -> Unit) {
    val messages = state.messages
    val listState = rememberLazyListState()
    // Follow the answer as it grows.
    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length, state.pending) {
        listState.scrollToItem(messages.size + if (state.pending != null) 1 else 0)
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        items(messages, key = { it.id.value }) { Message(it, onAction) }
        state.pending?.let { question ->
            item(key = "pending") {
                Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
                    Bubble(question, mine = true)
                    Bubble("", mine = false, waiting = true)
                }
            }
        }
        item(key = "end") {}
    }
}

@Composable
private fun Message(message: AssistantMessage, onAction: (AssistantAction) -> Unit) = Bubble(
    text = message.text,
    mine = message.role == AssistantRole.USER,
    waiting = message.streaming && message.text.isEmpty(),
) {
    if (message.links.isNotEmpty() && !message.streaming) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            message.links.forEach { link ->
                EdmsButton(
                    text = link.label,
                    onClick = { onAction(AssistantAction.OpenLink(link)) },
                    style = ButtonStyle.Secondary,
                    leadingIcon = EdmsIcons.ArrowUpRight,
                )
            }
        }
    }
}

/** One turn of the conversation. [waiting] stands in for an answer that has no words yet. */
@Composable
private fun Bubble(text: String, mine: Boolean, waiting: Boolean = false, links: @Composable () -> Unit = {}) {
    val speaker = stringResource(if (mine) Res.string.tools_assistant_you else Res.string.tools_assistant_it)
    val indent = if (mine) {
        Modifier.padding(start = EdmsTheme.spacing.xxl)
    } else {
        Modifier.padding(end = EdmsTheme.spacing.xxl)
    }
    EdmsCard(modifier = indent.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            val shown = if (waiting) stringResource(Res.string.tools_assistant_thinking) else text
            Text(
                shown,
                style = if (mine) EdmsTheme.typography.bodyStrong else EdmsTheme.typography.body,
                color = if (waiting) EdmsTheme.colors.textMuted else EdmsTheme.colors.text,
                modifier = Modifier.semantics { contentDescription = "$speaker: $shown" },
            )
            links()
        }
    }
}

private val previewState = AssistantUiState(
    messages = listOf(
        AssistantMessage(
            AssistantMessageId("1"), AssistantRole.USER, "What needs my approval?", emptyList(), false,
            Instant.parse("2026-06-10T09:00:00Z"),
        ),
        AssistantMessage(
            AssistantMessageId("2"), AssistantRole.ASSISTANT, "One memo is waiting for you.",
            listOf(AssistantLink("Year-end close", ItemTarget.Memo(MemoId("m")))), false,
            Instant.parse("2026-06-10T09:00:05Z"),
        ),
    ),
)

@Preview
@Composable
private fun AssistantLightPreview() = EdmsTheme(darkTheme = false) {
    AssistantScreen(previewState, {}, {}, SnackbarHostState())
}

@Preview
@Composable
private fun AssistantDarkPreview() = EdmsTheme(darkTheme = true) {
    AssistantScreen(previewState, {}, {}, SnackbarHostState())
}
