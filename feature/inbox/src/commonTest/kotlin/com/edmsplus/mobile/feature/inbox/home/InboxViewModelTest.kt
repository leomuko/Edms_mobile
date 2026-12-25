package com.edmsplus.mobile.feature.inbox.home

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.home.BadgeCounts
import com.edmsplus.mobile.core.navigation.InboxFilter
import com.edmsplus.mobile.core.navigation.InboxRoot
import com.edmsplus.mobile.core.navigation.InboxSegment
import com.edmsplus.mobile.feature.inbox.testing.FakeBadgeRepository
import com.edmsplus.mobile.feature.inbox.testing.FakeMemoRepository
import com.edmsplus.mobile.feature.inbox.testing.ViewModelTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class InboxViewModelTest : ViewModelTest() {
    private val memos = FakeMemoRepository()
    private val badges = FakeBadgeRepository(BadgeCounts(home = 0, inbox = 6, unreadMemos = 3, unreadLetters = 2, unreadCirculars = 1, notifications = 0, messages = 4, workflowsAwaiting = 0))

    @Test
    fun opensOnTheSegmentOfTheKeyWithTheUnreadCountsOfEachTab() = runTest {
        val viewModel = InboxViewModel(InboxRoot(InboxSegment.Letters, InboxFilter.Unread), badges, memos, SavedStateHandle())
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertEquals(InboxSegment.Letters, state.segment)
            assertEquals(3, state.memosUnread)
            assertEquals(2, state.lettersUnread)
            assertEquals(1, state.circularsUnread)
            assertEquals(4, state.messagesUnread)
        }
    }

    @Test
    fun selectingASegmentSwitchesAndSurvivesProcessDeathThroughTheSavedHandle() = runTest {
        val handle = SavedStateHandle()
        InboxViewModel(InboxRoot(), badges, memos, handle).also { first ->
            first.state.test {
                skipItems(0)
                first.onAction(InboxAction.SelectSegment(InboxSegment.Circulars))
                assertEquals(InboxSegment.Circulars, expectMostRecentItem().segment)
            }
        }
        // A new ViewModel with the same handle, as after process death, starts where the user was.
        InboxViewModel(InboxRoot(), badges, memos, handle).state.test {
            assertEquals(InboxSegment.Circulars, expectMostRecentItem().segment)
        }
    }

    @Test
    fun badgeChangesReachTheTabsWhileTheScreenIsOpen() = runTest {
        val viewModel = InboxViewModel(InboxRoot(), badges, memos, SavedStateHandle())
        viewModel.state.test {
            expectMostRecentItem()
            badges.counts.value = badges.counts.value.copy(unreadMemos = 0, messages = 0)
            val state = expectMostRecentItem()
            assertEquals(0, state.memosUnread)
            assertEquals(0, state.messagesUnread)
        }
    }

    @Test
    fun composingIsOfferedOnlyWithAccessToMemos() = runTest {
        InboxViewModel(InboxRoot(), badges, memos, SavedStateHandle()).state.test {
            assertTrue(expectMostRecentItem().canCompose)
            memos.countsState.value = LoadState.Failed(DataError.Forbidden)
            assertFalse(expectMostRecentItem().canCompose)
        }
    }

    @Test
    fun beingOfflineStillAllowsComposing() = runTest {
        memos.countsState.value = LoadState.Failed(DataError.Offline)
        InboxViewModel(InboxRoot(), badges, memos, SavedStateHandle()).state.test {
            assertTrue(expectMostRecentItem().canCompose)
        }
    }
}
