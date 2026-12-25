package com.edmsplus.mobile.shared

import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.core.domain.session.SessionOwner
import com.edmsplus.mobile.core.domain.session.owner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class SessionBoundCleanerTest {
    private val session = MutableStateFlow<Session>(activeIn(104))
    private val changes = mutableListOf<Pair<SessionOwner?, SessionOwner?>>()
    private val holder = object : SessionBound {
        override fun onOwnerChanged(from: SessionOwner?, to: SessionOwner?) {
            changes += from to to
        }
    }

    // Unconfined so the collector reacts at once, like Main.immediate in the app.
    private fun TestScope.start() {
        SessionBoundCleaner(CoroutineScope(UnconfinedTestDispatcher(testScheduler)), session) { listOf(holder) }
    }

    @Test
    fun `starting the app is not a change`() = runTest {
        start()
        assertEquals(emptyList(), changes)
    }

    @Test
    fun `signing out and in again as the same person is two changes`() = runTest {
        start()
        session.value = Session.SignedOut
        session.value = activeIn(104)
        val me = activeIn(104).owner
        assertEquals(listOf(me to null, null to me), changes)
    }

    @Test
    fun `switching workspace is a change but editing the profile is not`() = runTest {
        start()
        session.value = activeIn(104).let { it.copy(user = it.user.copy(name = "New name")) }
        assertEquals(emptyList(), changes)
        session.value = activeIn(212)
        assertEquals(listOf(activeIn(104).owner to activeIn(212).owner), changes)
    }
}
