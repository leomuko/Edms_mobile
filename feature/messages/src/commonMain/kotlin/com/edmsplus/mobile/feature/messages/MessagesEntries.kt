package com.edmsplus.mobile.feature.messages

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.Chat
import com.edmsplus.mobile.core.navigation.ConversationInfo
import com.edmsplus.mobile.core.navigation.Conversations
import com.edmsplus.mobile.core.navigation.NewGroup
import com.edmsplus.mobile.core.navigation.NewMessage
import com.edmsplus.mobile.feature.messages.chat.ChatRoute
import com.edmsplus.mobile.feature.messages.conversations.ConversationsRoute
import com.edmsplus.mobile.feature.messages.info.ConversationInfoRoute
import com.edmsplus.mobile.feature.messages.newchat.NewGroupRoute
import com.edmsplus.mobile.feature.messages.newchat.NewMessageRoute

/** Navigation entries owned by feature:messages (conversations and chat). */
fun EntryProviderScope<NavKey>.messagesEntries(navigator: AppNavigator) {
    entry<Conversations> { ConversationsRoute(navigator) }
    entry<Chat> { key -> ChatRoute(key.conversationId, navigator) }
    entry<NewMessage> { NewMessageRoute(navigator) }
    entry<NewGroup> { NewGroupRoute(navigator) }
    entry<ConversationInfo> { key -> ConversationInfoRoute(key.conversationId, navigator) }
}
