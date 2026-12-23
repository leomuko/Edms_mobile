package com.edmsplus.mobile.feature.inbox.memos

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.communications.MemoFilter
import com.edmsplus.mobile.core.navigation.InboxFilter
import com.edmsplus.mobile.feature.inbox.memos.list.MemoChip
import com.edmsplus.mobile.feature.inbox.memos.list.MemoListAction
import com.edmsplus.mobile.feature.inbox.memos.list.MemoListEffect
import com.edmsplus.mobile.feature.inbox.memos.list.MemoListViewModel
import com.edmsplus.mobile.feature.inbox.testing.FakeMemoRepository
import com.edmsplus.mobile.feature.inbox.testing.FixedClock
import com.edmsplus.mobile.feature.inbox.testing.Now
import com.edmsplus.mobile.feature.inbox.testing.ViewModelTest
import com.edmsplus.mobile.feature.inbox.testing.memo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class MemoListViewModelTest : ViewModelTest() {
    private val repository = FakeMemoRepository(
        listOf(
            memo("1", readAt = null),
            memo("2", readAt = Now),
            memo("3", readAt = null, required = com.edmsplus.mobile.core.domain.communications.RequiredResponse.ACKNOWLEDGE),
            memo("4", sentByMe = true, readAt = Now),
        ),
    )

    private fun viewModel(chip: MemoChip = MemoChip.Inbox, pageSize: Int = 30) = MemoListViewModel(chip, repository, FixedClock, pageSize)

    private fun MemoListViewModel.memoIds() = (state.value.memos as LoadState.Content).value.items.map { it.id.value }

    @Test
    fun homeShortcutsOpenOnTheMatchingChip() {
        assertEquals(MemoChip.Inbox, MemoChip.from(InboxFilter.Default))
        assertEquals(MemoChip.Unread, MemoChip.from(InboxFilter.Unread))
        assertEquals(MemoChip.NeedsAction, MemoChip.from(InboxFilter.NeedsAction))
    }

    @Test
    fun startsOnTheGivenChipAndAsksForThatFilter() = runTest {
        val viewModel = viewModel(MemoChip.Unread)
        assertEquals(MemoChip.Unread, viewModel.state.value.chip)
        assertEquals(MemoFilter.UNREAD, repository.requestedFilters.first())
        assertEquals(listOf("1", "3"), viewModel.memoIds())
    }

    @Test
    fun selectingAChipChangesTheFilterAndKeepsTheCountsOfTheChips() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(MemoListAction.SelectChip(MemoChip.Sent))
        assertEquals(MemoFilter.SENT, repository.requestedFilters.last())
        assertEquals(listOf("4"), viewModel.memoIds())
        assertEquals(2, viewModel.state.value.counts.unread)
        assertEquals(1, viewModel.state.value.counts.needsAction)
    }

    @Test
    fun draftsChipShowsDraftsWithoutAskingForAMemoFilter() = runTest {
        val viewModel = viewModel()
        val asked = repository.requestedFilters.size
        viewModel.onAction(MemoListAction.SelectChip(MemoChip.Drafts))
        assertEquals(MemoChip.Drafts, viewModel.state.value.chip)
        assertEquals(asked, repository.requestedFilters.size)
        assertIs<LoadState.Content<*>>(viewModel.state.value.drafts)
    }

    @Test
    fun searchWaitsForTheUserToStopTypingAndKeepsTheOldRowsMeanwhile() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(MemoListAction.QueryChanged("Subject 3"))
        assertEquals("Subject 3", viewModel.state.value.query)
        assertEquals(3, viewModel.memoIds().size, "still the previous result while typing")
        pass(300)
        assertEquals("Subject 3", repository.requestedQueries.last())
        assertEquals(listOf("3"), viewModel.memoIds())
    }

    @Test
    fun loadMoreAsksForAnotherPageUntilThereIsNothingLeft() = runTest {
        val many = FakeMemoRepository((1..5).map { memo("m$it") })
        val viewModel = MemoListViewModel(MemoChip.Inbox, many, FixedClock, pageSize = 2)
        assertEquals(listOf("m1", "m2"), (viewModel.state.value.memos as LoadState.Content).value.items.map { it.id.value })
        assertTrue((viewModel.state.value.memos as LoadState.Content).value.hasMore)

        viewModel.onAction(MemoListAction.LoadMore)
        assertEquals(4, (viewModel.state.value.memos as LoadState.Content).value.items.size)
        viewModel.onAction(MemoListAction.LoadMore)
        assertEquals(5, (viewModel.state.value.memos as LoadState.Content).value.items.size)

        viewModel.onAction(MemoListAction.LoadMore)
        assertEquals(listOf(2, 4, 6), many.requestedLimits, "no request after the last page")
        assertEquals(false, viewModel.state.value.loadingMore)
    }

    @Test
    fun anotherFilterStartsAgainFromTheFirstPage() = runTest {
        val many = FakeMemoRepository((1..5).map { memo("m$it") })
        val viewModel = MemoListViewModel(MemoChip.Inbox, many, FixedClock, pageSize = 2)
        viewModel.onAction(MemoListAction.LoadMore)
        viewModel.onAction(MemoListAction.SelectChip(MemoChip.Unread))
        assertEquals(2, many.requestedLimits.last())
    }

    @Test
    fun swipingAnUnreadMemoMarksItReadAndTellsTheUser() = runTest {
        val viewModel = viewModel()
        viewModel.effects.test {
            viewModel.onAction(MemoListAction.ToggleRead(MemoId("1")))
            assertEquals(MemoListEffect.MarkedRead(read = true), awaitItem())
        }
        assertTrue("markRead:1" in repository.calls)
    }

    @Test
    fun swipingAReadMemoMarksItUnread() = runTest {
        val viewModel = viewModel()
        viewModel.effects.test {
            viewModel.onAction(MemoListAction.ToggleRead(MemoId("2")))
            assertEquals(MemoListEffect.MarkedRead(read = false), awaitItem())
        }
        assertTrue("markUnread:2" in repository.calls)
    }

    @Test
    fun memosTheUserSentHaveNoReadStateToToggle() = runTest {
        val viewModel = viewModel(MemoChip.Sent)
        viewModel.onAction(MemoListAction.ToggleRead(MemoId("4")))
        assertTrue(repository.calls.none { it.startsWith("mark") })
    }

    @Test
    fun aFailedToggleIsReportedAndNothingElseChanges() = runTest {
        val viewModel = viewModel()
        repository.failNext = DataError.Offline
        viewModel.effects.test {
            viewModel.onAction(MemoListAction.ToggleRead(MemoId("2")))
            assertEquals(MemoListEffect.Failed(DataError.Offline), awaitItem())
        }
    }
}
