package com.edmsplus.mobile.core.navigation

import kotlinx.serialization.Serializable

/** feature:messages (wave 2). Reached from a top bar icon in Inbox and from More. */
@Serializable
data object Conversations : EdmsKey

@Serializable
data class Chat(val conversationId: String) : EdmsKey

@Serializable
data object NewMessage : EdmsKey

@Serializable
data object NewGroup : EdmsKey

@Serializable
data class ConversationInfo(val conversationId: String) : EdmsKey
