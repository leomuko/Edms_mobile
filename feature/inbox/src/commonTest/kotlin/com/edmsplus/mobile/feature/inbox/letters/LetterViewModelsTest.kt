package com.edmsplus.mobile.feature.inbox.letters

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.LetterId
import com.edmsplus.mobile.core.domain.communications.LetterDirection
import com.edmsplus.mobile.core.domain.communications.LetterFilter
import com.edmsplus.mobile.core.navigation.InboxFilter
import com.edmsplus.mobile.feature.inbox.testing.FakeLetterRepository
import com.edmsplus.mobile.feature.inbox.testing.FixedClock
import com.edmsplus.mobile.feature.inbox.testing.Now
import com.edmsplus.mobile.feature.inbox.testing.ViewModelTest
import com.edmsplus.mobile.feature.inbox.testing.letter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class LetterViewModelsTest : ViewModelTest() {
    private val repository = FakeLetterRepository(
        listOf(
            letter("in-unread"),
            letter("in-read", readAt = Now),
            letter("ack", requiresAcknowledgement = true, readAt = Now),
            letter("acked", requiresAcknowledgement = true, readAt = Now, acknowledgedAt = Now),
            letter("out", direction = LetterDirection.OUT_TRAY),
            letter("out-ack", direction = LetterDirection.OUT_TRAY, requiresAcknowledgement = true),
        ),
    )

    private fun list(filter: LetterFilter = LetterFilter.IN_TRAY) = LetterListViewModel(filter, repository, FixedClock)

    private fun LetterListViewModel.ids() = (state.value.letters as LoadState.Content).value.map { it.id.value }

    @Test
    fun filtersSeparateInTrayUnreadAndOutTray() = runTest {
        assertEquals(listOf("in-unread", "in-read", "ack", "acked"), list().ids())
        assertEquals(listOf("in-unread"), list(LetterFilter.UNREAD).ids())
        assertEquals(listOf("out", "out-ack"), list(LetterFilter.OUT_TRAY).ids())
    }

    @Test
    fun homeFiltersMapToTheClosestLetterChip() {
        assertEquals(LetterFilter.IN_TRAY, InboxFilter.Default.toLetterFilter())
        assertEquals(LetterFilter.UNREAD, InboxFilter.Unread.toLetterFilter())
        assertEquals(LetterFilter.IN_TRAY, InboxFilter.NeedsAction.toLetterFilter())
    }

    @Test
    fun searchAndFilterChangesKeepTheListOnScreen() = runTest {
        val viewModel = list()
        viewModel.onAction(LetterListAction.SelectFilter(LetterFilter.OUT_TRAY))
        assertEquals(listOf("out", "out-ack"), viewModel.ids())
        viewModel.onAction(LetterListAction.QueryChanged("out-ack"))
        pass(300)
        assertEquals(listOf("out-ack"), viewModel.ids())
        assertEquals("out-ack", viewModel.state.value.query)
    }

    @Test
    fun toggleReadWorksForInTrayLettersOnly() = runTest {
        val viewModel = list()
        viewModel.effects.test {
            viewModel.onAction(LetterListAction.ToggleRead(LetterId("in-unread")))
            assertEquals(LetterListEffect.MarkedRead(read = true), awaitItem())
            viewModel.onAction(LetterListAction.ToggleRead(LetterId("in-read")))
            assertEquals(LetterListEffect.MarkedRead(read = false), awaitItem())
        }
        val outTray = list(LetterFilter.OUT_TRAY)
        outTray.onAction(LetterListAction.ToggleRead(LetterId("out")))
        assertTrue(repository.calls.none { it.endsWith(":out") })
    }

    @Test
    fun countsComeFromTheRepository() = runTest {
        val counts = list().state.value.counts
        assertEquals(1, counts.unread)
        assertEquals(1, counts.needsAction)
    }

    // -- detail -------------------------------------------------------------------------------------------------

    private fun detail(id: String) = LetterDetailViewModel(LetterId(id), repository, FixedClock)

    @Test
    fun openingAnInTrayLetterMarksItReadOutTrayIsLeftAlone() = runTest {
        detail("in-unread")
        detail("out")
        assertEquals(listOf("markRead:in-unread"), repository.calls)
    }

    @Test
    fun acknowledgeIsOnlyOfferedForInTrayLettersThatAskForIt() = runTest {
        assertTrue(detail("ack").state.value.canAcknowledge)
        assertFalse(detail("acked").state.value.canAcknowledge)
        assertFalse(detail("in-read").state.value.canAcknowledge)
        assertFalse(detail("out-ack").state.value.canAcknowledge, "the organisation sent it, nobody acknowledges it")
    }

    @Test
    fun acknowledgingRemovesTheRequirementOnce() = runTest {
        val viewModel = detail("ack")
        viewModel.effects.test {
            viewModel.onAction(LetterDetailAction.Acknowledge)
            assertEquals(LetterDetailEffect.Acknowledged, awaitItem())
            viewModel.onAction(LetterDetailAction.Acknowledge)
            expectNoEvents()
        }
        assertEquals(1, repository.calls.count { it == "acknowledge:ack" })
        assertFalse(viewModel.state.value.canAcknowledge)
    }

    @Test
    fun aFailedAcknowledgeIsReportedAndCanBeTriedAgain() = runTest {
        val viewModel = detail("ack")
        repository.failNext = DataError.Offline
        viewModel.effects.test {
            viewModel.onAction(LetterDetailAction.Acknowledge)
            assertEquals(LetterDetailEffect.Failed(DataError.Offline), awaitItem())
        }
        assertTrue(viewModel.state.value.canAcknowledge)
        assertFalse(viewModel.state.value.acknowledging)
    }

    @Test
    fun markUnreadIsNotOfferedOnOutTrayLetters() = runTest {
        assertTrue(detail("in-read").state.value.canMarkUnread)
        assertFalse(detail("out").state.value.canMarkUnread)
        val viewModel = detail("out")
        viewModel.onAction(LetterDetailAction.MarkUnread)
        assertTrue(repository.calls.none { it.startsWith("markUnread") })
    }
}
