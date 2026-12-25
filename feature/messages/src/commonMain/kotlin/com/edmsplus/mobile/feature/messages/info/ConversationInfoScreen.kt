package com.edmsplus.mobile.feature.messages.info

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.AvatarStack
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsSwitchRow
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.PersonRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.messages.Conversation
import com.edmsplus.mobile.core.domain.messages.ConversationKind
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_add_members
import com.edmsplus.mobile.feature.messages.resources.msg_group_members
import com.edmsplus.mobile.feature.messages.resources.msg_info
import com.edmsplus.mobile.feature.messages.resources.msg_info_direct
import com.edmsplus.mobile.feature.messages.resources.msg_leave
import com.edmsplus.mobile.feature.messages.resources.msg_members
import com.edmsplus.mobile.feature.messages.resources.msg_mute
import com.edmsplus.mobile.feature.messages.resources.msg_mute_hint
import com.edmsplus.mobile.feature.messages.resources.msg_remove_member
import com.edmsplus.mobile.feature.messages.resources.msg_rename
import com.edmsplus.mobile.feature.messages.resources.msg_you
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun ConversationInfoScreen(
    state: ConversationInfoUiState,
    onAction: (ConversationInfoAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(stringResource(Res.string.msg_info), onBack = onBack) },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        StateHost(
            state = state.content,
            onRetry = { onAction(ConversationInfoAction.Retry) },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) { conversation ->
            Details(conversation, state, onAction)
        }
    }
    state.content.contentOrNull()?.let { InfoDialogs(it, state, onAction) }
}

@Composable
private fun Details(
    conversation: Conversation,
    state: ConversationInfoUiState,
    onAction: (ConversationInfoAction) -> Unit,
) {
    val isGroup = conversation.kind == ConversationKind.GROUP
    val side = Modifier.padding(horizontal = EdmsTheme.spacing.lg)
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "header") { Header(conversation) }
        item(key = "mute") {
            EdmsSwitchRow(
                title = stringResource(Res.string.msg_mute),
                subtitle = stringResource(Res.string.msg_mute_hint),
                checked = conversation.muted,
                onCheckedChange = { onAction(ConversationInfoAction.SetMuted(it)) },
                modifier = side,
                icon = EdmsIcons.BellOff,
                enabled = !state.busy,
            )
        }
        if (isGroup) {
            item(key = "manage") {
                Column(side) {
                    EdmsButton(
                        stringResource(Res.string.msg_rename),
                        onClick = { onAction(ConversationInfoAction.OpenRename) },
                        style = ButtonStyle.Text,
                        leadingIcon = EdmsIcons.Pencil,
                        enabled = !state.busy,
                    )
                    EdmsButton(
                        stringResource(Res.string.msg_add_members),
                        onClick = { onAction(ConversationInfoAction.OpenAddMembers) },
                        style = ButtonStyle.Text,
                        leadingIcon = EdmsIcons.UserPlus,
                        enabled = !state.busy,
                    )
                }
            }
        }
        item(key = "members-header") { SectionHeader(stringResource(Res.string.msg_group_members), Modifier.padding(horizontal = EdmsTheme.spacing.lg)) }
        items(conversation.members, key = { it.userNo.value }) { member ->
            MemberRow(member, isMe = member.userNo == state.me, removable = isGroup, state.busy, onAction)
        }
        if (isGroup) {
            item(key = "leave") {
                EdmsButton(
                    stringResource(Res.string.msg_leave),
                    onClick = { onAction(ConversationInfoAction.RequestLeave) },
                    modifier = Modifier.fillMaxWidth().padding(EdmsTheme.spacing.lg),
                    style = ButtonStyle.Danger,
                    leadingIcon = EdmsIcons.LogOut,
                    enabled = !state.busy,
                )
            }
        }
    }
}

@Composable
private fun Header(conversation: Conversation) {
    val isGroup = conversation.kind == ConversationKind.GROUP
    Column(
        Modifier.fillMaxWidth().padding(EdmsTheme.spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
    ) {
        if (isGroup) {
            AvatarStack(conversation.members.map { it.toUi() }, size = 40.dp, max = 4)
        } else {
            val other = conversation.members.firstOrNull { it.name == conversation.title }
            if (other != null) Avatar(other.toUi(), size = 72.dp) else Avatar(conversation.title, size = 72.dp)
        }
        Text(
            conversation.title,
            Modifier.semantics { heading() },
            style = EdmsTheme.typography.title,
            color = EdmsTheme.colors.text,
            textAlign = TextAlign.Center,
        )
        Text(
            if (isGroup) {
                pluralStringResource(Res.plurals.msg_members, conversation.members.size, conversation.members.size)
            } else {
                stringResource(Res.string.msg_info_direct)
            },
            style = EdmsTheme.typography.bodySmall,
            color = EdmsTheme.colors.textMuted,
        )
    }
}

@Composable
private fun MemberRow(
    member: Person,
    isMe: Boolean,
    removable: Boolean,
    busy: Boolean,
    onAction: (ConversationInfoAction) -> Unit,
) {
    val you = stringResource(Res.string.msg_you)
    PersonRow(
        person = member.toUi().let { if (isMe) it.copy(name = "${it.name} ($you)") else it },
        modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
        trailing = if (removable && !isMe) {
            {
                EdmsIconButton(
                    EdmsIcons.X,
                    stringResource(Res.string.msg_remove_member, member.name),
                    onClick = { onAction(ConversationInfoAction.RequestRemove(member)) },
                    enabled = !busy,
                )
            }
        } else {
            null
        },
    )
}
