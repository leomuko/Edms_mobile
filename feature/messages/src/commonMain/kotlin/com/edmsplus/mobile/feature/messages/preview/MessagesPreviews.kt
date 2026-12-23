package com.edmsplus.mobile.feature.messages.preview

import androidx.compose.runtime.Composable
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.feature.messages.chat.ChatContent
import com.edmsplus.mobile.feature.messages.chat.ChatScreen
import com.edmsplus.mobile.feature.messages.chat.ChatUiState
import com.edmsplus.mobile.feature.messages.chat.buildChatItems
import com.edmsplus.mobile.feature.messages.conversations.ConversationsScreen
import com.edmsplus.mobile.feature.messages.conversations.ConversationsUiState
import com.edmsplus.mobile.feature.messages.info.ConversationInfoScreen
import com.edmsplus.mobile.feature.messages.info.ConversationInfoUiState
import com.edmsplus.mobile.feature.messages.newchat.NewGroupScreen
import com.edmsplus.mobile.feature.messages.newchat.NewGroupUiState
import com.edmsplus.mobile.feature.messages.newchat.NewMessageScreen
import com.edmsplus.mobile.feature.messages.newchat.NewMessageUiState
import kotlin.time.Clock
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
private fun ConversationsPreview(dark: Boolean) = EdmsTheme(darkTheme = dark) {
    val state = ConversationsUiState(content = LoadState.Content(listOf(PreviewData.group, PreviewData.direct)))
    ConversationsScreen(state, {}, {}, {}, {}, {})
}

@Composable
private fun ChatPreview(dark: Boolean) = EdmsTheme(darkTheme = dark) {
    val zone = TimeZoneContext.System.currentTimeZone()
    val items = buildChatItems(PreviewData.messages, Clock.System.now().toLocalDateTime(zone).date, zone)
    val content = ChatContent(PreviewData.group, PreviewData.messages, items)
    ChatScreen(ChatUiState(content = LoadState.Content(content), draft = "On my way"), {}, {}, {}, {})
}

@Composable
private fun NewMessagePreview(dark: Boolean) = EdmsTheme(darkTheme = dark) {
    NewMessageScreen(NewMessageUiState(people = LoadState.Content(PreviewData.people)), {}, {}, {})
}

@Composable
private fun NewGroupPreview(dark: Boolean) = EdmsTheme(darkTheme = dark) {
    val state = NewGroupUiState(people = LoadState.Content(PreviewData.people), attempted = true)
    NewGroupScreen(state, {}, {})
}

@Composable
private fun InfoPreview(dark: Boolean) = EdmsTheme(darkTheme = dark) {
    val state = ConversationInfoUiState(content = LoadState.Content(PreviewData.group), me = PreviewData.me.userNo)
    ConversationInfoScreen(state, {}, {})
}

@Preview
@Composable
private fun ConversationsLight() = ConversationsPreview(false)

@Preview
@Composable
private fun ConversationsDark() = ConversationsPreview(true)

@Preview
@Composable
private fun ChatLight() = ChatPreview(false)

@Preview
@Composable
private fun ChatDark() = ChatPreview(true)

@Preview
@Composable
private fun NewMessageLight() = NewMessagePreview(false)

@Preview
@Composable
private fun NewMessageDark() = NewMessagePreview(true)

@Preview
@Composable
private fun NewGroupLight() = NewGroupPreview(false)

@Preview
@Composable
private fun NewGroupDark() = NewGroupPreview(true)

@Preview
@Composable
private fun InfoLight() = InfoPreview(false)

@Preview
@Composable
private fun InfoDark() = InfoPreview(true)
