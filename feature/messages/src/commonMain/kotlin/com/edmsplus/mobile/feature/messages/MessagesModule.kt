package com.edmsplus.mobile.feature.messages

import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.feature.messages.chat.ChatViewModel
import com.edmsplus.mobile.feature.messages.conversations.ConversationsViewModel
import com.edmsplus.mobile.feature.messages.info.ConversationInfoViewModel
import com.edmsplus.mobile.feature.messages.newchat.NewGroupViewModel
import com.edmsplus.mobile.feature.messages.newchat.NewMessageViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** Koin bindings for feature:messages. Conversation ids come in through `parametersOf`. */
val messagesModule = module {
    single { ChatDrafts() } bind SessionBound::class
    viewModel { ConversationsViewModel(conversations = get()) }
    viewModel { params ->
        ChatViewModel(conversationId = params.get<ConversationId>(), conversations = get(), drafts = get())
    }
    viewModel { NewMessageViewModel(conversations = get(), directory = get(), session = get()) }
    viewModel { NewGroupViewModel(conversations = get(), directory = get(), session = get()) }
    viewModel { params ->
        ConversationInfoViewModel(
            conversationId = params.get<ConversationId>(),
            conversations = get(),
            directory = get(),
            session = get(),
        )
    }
}
