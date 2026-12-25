package com.edmsplus.mobile.feature.inbox.circulars

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.CircularId
import com.edmsplus.mobile.core.domain.communications.CircularFilter
import com.edmsplus.mobile.core.navigation.InboxFilter
import com.edmsplus.mobile.feature.inbox.testing.FakeCircularRepository
import com.edmsplus.mobile.feature.inbox.testing.FixedClock
import com.edmsplus.mobile.feature.inbox.testing.Now
import com.edmsplus.mobile.feature.inbox.testing.ViewModelTest
import com.edmsplus.mobile.feature.inbox.testing.circular
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class CircularViewModelsTest : ViewModelTest() {
    private val repository = FakeCircularRepository(
        listOf(
            circular("plain"),
            circular("ack", requiresAcknowledgement = true),
            circular("acked", requiresAcknowledgement = true, readAt = Now, acknowledgedAt = Now),
        ),
    )

    private fun list(filter: CircularFilter = CircularFilter.ALL) = CircularListViewModel(filter, repository, FixedClock)

    private fun CircularListViewModel.ids() = (state.value.circulars as LoadState.Content).value.map { it.id.value }

    @Test
    fun homeFiltersMapOneToOne() {
        assertEquals(CircularFilter.ALL, InboxFilter.Default.toCircularFilter())
        assertEquals(CircularFilter.UNREAD, InboxFilter.Unread.toCircularFilter())
        assertEquals(CircularFilter.NEEDS_ACTION, InboxFilter.NeedsAction.toCircularFilter())
    }

    @Test
    fun needsActionListsOnlyCircularsStillToBeAcknowledged() = runTest {
        assertEquals(listOf("plain", "ack", "acked"), list().ids())
        assertEquals(listOf("ack"), list(CircularFilter.NEEDS_ACTION).ids())
        assertEquals(listOf("plain", "ack"), list(CircularFilter.UNREAD).ids())
    }

    @Test
    fun selectingAFilterAndSearchingKeepsRowsUntilTheNewOnesArrive() = runTest {
        val viewModel = list()
        viewModel.onAction(CircularListAction.SelectFilter(CircularFilter.NEEDS_ACTION))
        assertEquals(listOf("ack"), viewModel.ids())
        viewModel.onAction(CircularListAction.QueryChanged("zzz"))
        assertEquals(listOf("ack"), viewModel.ids())
        pass(300)
        assertEquals(emptyList(), viewModel.ids())
    }

    private fun detail(id: String) = CircularDetailViewModel(CircularId(id), repository, FixedClock)

    @Test
    fun openingMarksItRead() = runTest {
        detail("plain")
        assertTrue("markRead:plain" in repository.calls)
    }

    @Test
    fun acknowledgeIsOnlyOfferedWhenRequestedAndNotYetDone() = runTest {
        assertFalse(detail("plain").state.value.canAcknowledge)
        assertTrue(detail("ack").state.value.canAcknowledge)
        assertFalse(detail("acked").state.value.canAcknowledge)
    }

    @Test
    fun acknowledgingConfirmsAndClearsTheAction() = runTest {
        val viewModel = detail("ack")
        viewModel.effects.test {
            viewModel.onAction(CircularDetailAction.Acknowledge)
            assertEquals(CircularDetailEffect.Acknowledged, awaitItem())
        }
        assertFalse(viewModel.state.value.canAcknowledge)
        assertEquals(1, repository.calls.count { it.startsWith("acknowledge") })
    }
}
