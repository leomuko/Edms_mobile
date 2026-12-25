package com.edmsplus.mobile.feature.messages.chat

import com.edmsplus.mobile.core.domain.messages.Message
import com.edmsplus.mobile.core.domain.messages.MessageStatus

/** What the user may do with a message. The sheet, accessibility actions and ViewModel all ask here. */
private val Message.delivered: Boolean
    get() = status == MessageStatus.SENT || status == MessageStatus.READ

val Message.canReply: Boolean get() = !deleted && delivered
val Message.canReact: Boolean get() = !deleted && delivered
val Message.canEdit: Boolean get() = fromMe && !deleted && delivered && text.isNotEmpty()
val Message.canDelete: Boolean get() = fromMe && !deleted && status != MessageStatus.SENDING
val Message.canRetry: Boolean get() = fromMe && !deleted && status == MessageStatus.FAILED
val Message.hasActions: Boolean get() = canReply || canReact || canEdit || canDelete

val ReactionChoices: List<String> = listOf("\uD83D\uDC4D", "\u2764\uFE0F", "\uD83D\uDE02", "\uD83D\uDE2E", "\uD83D\uDE4F", "\u2705")
