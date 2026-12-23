package com.edmsplus.mobile.feature.inbox.common

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

/** A confirmation from a screen that closes as it confirms. */
internal enum class InboxNotice { MarkedUnread, DraftSaved }

/** Carries such confirmations to the Inbox, which shows them. Only the latest one is kept. */
internal class InboxNotices {
    private val channel = Channel<InboxNotice>(Channel.CONFLATED)
    val notices = channel.receiveAsFlow()

    fun post(notice: InboxNotice) {
        channel.trySend(notice)
    }
}
