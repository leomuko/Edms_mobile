package com.edmsplus.mobile.shared

import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.core.domain.session.owner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Tells every [SessionBound] when the signed-in person or workspace changes, so nothing carries over. */
internal class SessionBoundCleaner(scope: CoroutineScope, session: StateFlow<Session>, holders: () -> List<SessionBound>) {
    init {
        scope.launch {
            var from = session.value.owner
            session.collect { current ->
                val to = current.owner
                if (to != from) {
                    val previous = from
                    from = to
                    holders().forEach { it.onOwnerChanged(previous, to) }
                }
            }
        }
    }
}
