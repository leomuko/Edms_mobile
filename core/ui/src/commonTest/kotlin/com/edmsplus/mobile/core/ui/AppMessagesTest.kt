package com.edmsplus.mobile.core.ui

import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.session.SessionOwner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AppMessagesTest {
    private val messages = AppMessages()
    private val shown = mutableListOf<String>()

    private fun owner(user: Long, workspace: Long) = SessionOwner(UserNo(user), WorkspaceId(workspace))

    @Test
    fun aMessageCutOffByItsScreenGoingAwayIsShownByTheNextOne() = runTest {
        messages.show("Uploads stopped")
        val first = launch { messages.displayEach { awaitCancellation() } }
        runCurrent()
        first.cancel()
        messages.onOwnerChanged(from = owner(1, 1), to = owner(1, 2))
        val second = launch { messages.displayEach { shown += it } }
        runCurrent()
        second.cancel()
        assertEquals(listOf("Uploads stopped"), shown)
    }

    @Test
    fun aMessageThatHasBeenShownIsNotShownAgain() = runTest {
        messages.show("Event saved")
        repeat(2) {
            val host = launch { messages.displayEach { shown += it } }
            runCurrent()
            host.cancel()
        }
        assertEquals(listOf("Event saved"), shown)
    }

    @Test
    fun aNewerMessageReplacesTheOneOnScreen() = runTest {
        val host = launch { messages.displayEach { shown += it; awaitCancellation() } }
        messages.show("Event saved")
        runCurrent()
        messages.show("Event deleted")
        runCurrent()
        host.cancel()
        assertEquals(listOf("Event saved", "Event deleted"), shown)
    }

    @Test
    fun signingOutDropsAMessageNobodySaw() = runTest {
        messages.show("Task deleted")
        messages.onOwnerChanged(from = owner(1, 1), to = null)
        messages.onOwnerChanged(from = null, to = owner(2, 1))
        val host = launch { messages.displayEach { shown += it } }
        runCurrent()
        host.cancel()
        assertEquals(emptyList(), shown)
    }
}
