package com.edmsplus.mobile.feature.documents.support

import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.core.domain.session.SessionOwner
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/** What was deleted, so a list screen can offer Undo even when the delete happened on a screen that has since closed. */
data class DeleteNotice(val items: List<ItemRef>, val count: Int, val firstName: String)

/** Buffers delete notices until a started screen shows the snackbar. Used when a file is deleted from its detail screen. */
class DeleteNotices : SessionBound {
    private val channel = Channel<DeleteNotice>(Channel.BUFFERED)

    val notices: Flow<DeleteNotice> = channel.receiveAsFlow()

    fun post(notice: DeleteNotice) {
        channel.trySend(notice)
    }

    /** Drops what nobody has shown yet: it names someone else's file. */
    override fun onOwnerChanged(from: SessionOwner?, to: SessionOwner?) {
        while (channel.tryReceive().isSuccess) Unit
    }
}
