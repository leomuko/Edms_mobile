package com.edmsplus.mobile.feature.inbox.memos

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.communications.RecipientStatus
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.feature.inbox.memos.detail.Completion
import com.edmsplus.mobile.feature.inbox.memos.detail.MemoDetailAction
import com.edmsplus.mobile.feature.inbox.memos.detail.MemoDetailEffect
import com.edmsplus.mobile.feature.inbox.memos.detail.MemoDetailTab
import com.edmsplus.mobile.feature.inbox.memos.detail.MemoDetailViewModel
import com.edmsplus.mobile.feature.inbox.memos.detail.MemoPending
import com.edmsplus.mobile.feature.inbox.memos.detail.RequiredAction
import com.edmsplus.mobile.feature.inbox.testing.Daniel
import com.edmsplus.mobile.feature.inbox.testing.FakeMemoRepository
import com.edmsplus.mobile.feature.inbox.testing.FixedClock
import com.edmsplus.mobile.feature.inbox.testing.Grace
import com.edmsplus.mobile.feature.inbox.testing.Now
import com.edmsplus.mobile.feature.inbox.testing.ViewModelTest
import com.edmsplus.mobile.feature.inbox.testing.memo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest

class MemoDetailViewModelTest : ViewModelTest() {
    private val repository = FakeMemoRepository(
        listOf(
            memo("plain"),
            memo("ack", required = RequiredResponse.ACKNOWLEDGE),
            memo("reply", required = RequiredResponse.FEEDBACK),
            memo("done", required = RequiredResponse.ACKNOWLEDGE, readAt = Now, acknowledgedAt = Now),
            memo("sent", sentByMe = true, readAt = Now, recipients = listOf(RecipientStatus(Grace, Now, null, null), RecipientStatus(Daniel, null, null, null))),
        ),
    )

    private fun viewModel(id: String) = MemoDetailViewModel(MemoId(id), repository, FixedClock)

    @Test
    fun openingAnUnreadMemoMarksItReadOnce() = runTest {
        viewModel("plain")
        assertEquals(listOf("markRead:plain"), repository.calls)
        // The memo changed (now read) and emitted again: it must not be marked a second time.
        assertEquals(1, repository.calls.count { it == "markRead:plain" })
    }

    @Test
    fun aReadMemoIsNotMarkedAgain() = runTest {
        viewModel("done")
        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun theRequiredActionIsPinnedUntilItIsDone() = runTest {
        assertEquals(RequiredAction.Acknowledge, viewModel("ack").state.value.requiredAction)
        assertEquals(RequiredAction.Reply, viewModel("reply").state.value.requiredAction)
        assertNull(viewModel("plain").state.value.requiredAction)
        assertNull(viewModel("done").state.value.requiredAction)
        assertNull(viewModel("sent").state.value.requiredAction)
    }

    @Test
    fun acknowledgingClearsTheRequiredActionAndConfirms() = runTest {
        val viewModel = viewModel("ack")
        viewModel.effects.test {
            viewModel.onAction(MemoDetailAction.Acknowledge)
            assertEquals(MemoDetailEffect.Completed(Completion.Acknowledged), awaitItem())
        }
        assertNull(viewModel.state.value.requiredAction)
        assertEquals(MemoPending.None, viewModel.state.value.pending)
    }

    @Test
    fun aFailedAcknowledgeKeepsTheActionAndSaysWhy() = runTest {
        val viewModel = viewModel("ack")
        repository.failNext = DataError.Offline
        viewModel.effects.test {
            viewModel.onAction(MemoDetailAction.Acknowledge)
            assertEquals(MemoDetailEffect.Failed(DataError.Offline), awaitItem())
        }
        assertEquals(RequiredAction.Acknowledge, viewModel.state.value.requiredAction)
        assertEquals(MemoPending.None, viewModel.state.value.pending)
    }

    @Test
    fun oneThingRunsAtATime() = runTest {
        val viewModel = viewModel("ack")
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        viewModel.onAction(MemoDetailAction.Acknowledge)
        assertEquals(MemoPending.Acknowledging, viewModel.state.value.pending)
        // Tapping again while the first request runs, or starting a comment, does nothing.
        viewModel.onAction(MemoDetailAction.Acknowledge)
        viewModel.onAction(MemoDetailAction.CommentChanged("Hi"))
        viewModel.onAction(MemoDetailAction.SendComment)
        gate.complete(Unit)
        assertEquals(1, repository.calls.count { it.startsWith("acknowledge") })
        assertTrue(repository.calls.none { it.startsWith("comment") })
    }

    @Test
    fun replyNeedsTextBeforeItCanBeSent() = runTest {
        val viewModel = viewModel("reply")
        viewModel.onAction(MemoDetailAction.OpenResponse)
        viewModel.onAction(MemoDetailAction.ResponseChanged("   "))
        viewModel.onAction(MemoDetailAction.SubmitResponse)
        assertEquals(true, viewModel.state.value.responseSheet?.showError)
        assertTrue(repository.calls.none { it.startsWith("respond") })

        // Typing clears the error again.
        viewModel.onAction(MemoDetailAction.ResponseChanged("Agreed"))
        assertEquals(false, viewModel.state.value.responseSheet?.showError)
    }

    @Test
    fun sendingAReplyClosesTheSheetAndRemovesTheAction() = runTest {
        val viewModel = viewModel("reply")
        viewModel.effects.test {
            viewModel.onAction(MemoDetailAction.OpenResponse)
            viewModel.onAction(MemoDetailAction.ResponseChanged("  Agreed  "))
            viewModel.onAction(MemoDetailAction.SubmitResponse)
            assertEquals(MemoDetailEffect.Completed(Completion.Responded), awaitItem())
        }
        assertTrue("respond:reply:Agreed" in repository.calls)
        assertNull(viewModel.state.value.responseSheet)
        assertNull(viewModel.state.value.requiredAction)
    }

    @Test
    fun aFailedReplyKeepsTheTextInTheSheet() = runTest {
        val viewModel = viewModel("reply")
        viewModel.onAction(MemoDetailAction.OpenResponse)
        viewModel.onAction(MemoDetailAction.ResponseChanged("Agreed"))
        repository.failNext = DataError.Unknown("x")
        viewModel.effects.test {
            viewModel.onAction(MemoDetailAction.SubmitResponse)
            assertEquals(MemoDetailEffect.Failed(DataError.Unknown("x")), awaitItem())
        }
        assertEquals("Agreed", viewModel.state.value.responseSheet?.text)
    }

    @Test
    fun commentsClearTheBoxWhenSent() = runTest {
        val viewModel = viewModel("done")
        viewModel.onAction(MemoDetailAction.CommentChanged("  Thanks  "))
        assertTrue(viewModel.state.value.canSendComment)
        viewModel.effects.test {
            viewModel.onAction(MemoDetailAction.SendComment)
            assertEquals(MemoDetailEffect.Completed(Completion.CommentAdded), awaitItem())
        }
        assertEquals("", viewModel.state.value.comment)
        assertTrue("comment:done:Thanks" in repository.calls)
    }

    @Test
    fun aBlankCommentCannotBeSent() = runTest {
        val viewModel = viewModel("done")
        viewModel.onAction(MemoDetailAction.CommentChanged("   "))
        assertFalse(viewModel.state.value.canSendComment)
        viewModel.onAction(MemoDetailAction.SendComment)
        assertTrue(repository.calls.none { it.startsWith("comment") })
    }

    @Test
    fun markUnreadMakesItUnreadAndLeavesSoItIsNotReadAgain() = runTest {
        val viewModel = viewModel("done")
        viewModel.effects.test {
            viewModel.onAction(MemoDetailAction.MarkUnread)
            assertEquals(MemoDetailEffect.Completed(Completion.MarkedUnread), awaitItem())
            assertEquals(MemoDetailEffect.Leave, awaitItem())
        }
        assertTrue("markUnread:done" in repository.calls)
        assertTrue(repository.calls.none { it.startsWith("markRead") }, "the memo is not marked read again")
    }

    @Test
    fun memosTheUserSentShowRecipientsAndCannotBeMarkedUnread() = runTest {
        val viewModel = viewModel("sent")
        val state = viewModel.state.value
        assertTrue(state.hasRecipientsTab)
        assertFalse(state.canMarkUnread)
        viewModel.onAction(MemoDetailAction.MarkUnread)
        assertTrue(repository.calls.none { it.startsWith("markUnread") })
        viewModel.onAction(MemoDetailAction.SelectTab(MemoDetailTab.Recipients))
        assertEquals(MemoDetailTab.Recipients, viewModel.state.value.tab)
        assertEquals(1, ((viewModel.state.value.memo as LoadState.Content).value.readCount))
    }

    @Test
    fun recipientListExpandsAndCollapses() = runTest {
        val viewModel = viewModel("plain")
        viewModel.onAction(MemoDetailAction.ToggleRecipients)
        assertTrue(viewModel.state.value.recipientsExpanded)
        viewModel.onAction(MemoDetailAction.ToggleRecipients)
        assertFalse(viewModel.state.value.recipientsExpanded)
    }

    @Test
    fun aMissingMemoIsAFailureThatRetryCanTryAgain() = runTest {
        val viewModel = viewModel("missing")
        assertEquals(LoadState.Failed(DataError.NotFound), viewModel.state.value.memo)
        repository.all.value = repository.all.value + memo("missing")
        viewModel.onAction(MemoDetailAction.Retry)
        assertNotNull((viewModel.state.value.memo as? LoadState.Content)?.value)
    }
}
