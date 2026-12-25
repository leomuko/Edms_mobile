package com.edmsplus.mobile.feature.inbox.memos

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.DraftId
import com.edmsplus.mobile.feature.inbox.memos.compose.Busy
import com.edmsplus.mobile.feature.inbox.memos.compose.MemoField
import com.edmsplus.mobile.feature.inbox.memos.compose.MemoFieldError
import com.edmsplus.mobile.feature.inbox.memos.compose.MemoOverlay
import com.edmsplus.mobile.feature.inbox.memos.compose.MemoForm
import com.edmsplus.mobile.feature.inbox.memos.compose.NewMemoAction
import com.edmsplus.mobile.feature.inbox.memos.compose.NewMemoEffect
import com.edmsplus.mobile.feature.inbox.memos.compose.RecipientList
import com.edmsplus.mobile.feature.inbox.testing.Daniel
import com.edmsplus.mobile.feature.inbox.testing.Grace
import com.edmsplus.mobile.feature.inbox.testing.Me
import com.edmsplus.mobile.feature.inbox.testing.Priya
import com.edmsplus.mobile.feature.inbox.testing.memo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest

class NewMemoSendingTest : NewMemoTestBase() {
    // -- sending ------------------------------------------------------------------------------------------------

    @Test
    fun sendingAsksToConfirmWithTheNumberOfPeopleAfterDepartmentsAreExpanded() = runTest {
        repository.resolve = { DataResult.Success(listOf(Daniel, Grace, Priya)) }
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.onAction(NewMemoAction.Send)
        assertEquals(MemoOverlay.SendConfirm(3), viewModel.state.value.overlay)
        assertTrue(repository.sentDrafts.isEmpty(), "nothing is sent before the user confirms")
        assertEquals(Busy.None, viewModel.state.value.busy)
    }

    @Test
    fun confirmingSendsTheMemoOnceAndShowsTheResult() = runTest {
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.dispatch(NewMemoAction.Send, NewMemoAction.ConfirmSend)
        val sent = assertNotNull(viewModel.state.value.sent)
        assertEquals("sent", sent.memo.id.value)
        assertEquals(1, repository.sentDrafts.size)
        assertEquals("Budget", repository.sentDrafts.single().subject)
    }

    @Test
    fun aSecondTapOnSendWhileTheFirstIsRunningDoesNothing() = runTest {
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.onAction(NewMemoAction.Send)
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        viewModel.onAction(NewMemoAction.ConfirmSend)
        assertEquals(Busy.Sending, viewModel.state.value.busy)
        viewModel.dispatch(NewMemoAction.ConfirmSend, NewMemoAction.Send, NewMemoAction.Back, NewMemoAction.ConfirmDiscard)
        gate.complete(Unit)
        assertEquals(1, repository.sentDrafts.size)
        assertTrue(repository.calls.none { it.startsWith("discardDraft") })
        assertNotNull(viewModel.state.value.sent)
    }

    @Test
    fun aSentMemoIsNotSavedAgainAsADraft() = runTest {
        val viewModel = viewModel()
        viewModel.fillValidForm()
        pass(800)
        val savedBefore = repository.savedDrafts.size
        viewModel.dispatch(NewMemoAction.Send, NewMemoAction.ConfirmSend)
        viewModel.onAction(NewMemoAction.SubjectChanged("Budget edited"))
        pass(2000)
        assertEquals(savedBefore, repository.savedDrafts.size)
    }

    @Test
    fun theServerCanRefuseAFieldAndTheFormScrollsToIt() = runTest {
        repository.sendResult = { DataResult.Failure(DataError.Validation(mapOf("subject" to "bad"))) }
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.dispatch(NewMemoAction.Send)
        viewModel.effects.test {
            viewModel.onAction(NewMemoAction.ConfirmSend)
            assertEquals(NewMemoEffect.ScrollTo(MemoField.Subject), awaitItem())
        }
        assertEquals(MemoFieldError.SubjectRequired, viewModel.state.value.errors[MemoField.Subject])
        assertEquals(Busy.None, viewModel.state.value.busy)
        assertNull(viewModel.state.value.sent)
    }

    @Test
    fun anyOtherSendFailureKeepsTheFormAndCanBeRetried() = runTest {
        repository.sendResult = { DataResult.Failure(DataError.Offline) }
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.onAction(NewMemoAction.Send)
        viewModel.effects.test {
            viewModel.onAction(NewMemoAction.ConfirmSend)
            assertEquals(NewMemoEffect.Failed(DataError.Offline), awaitItem())
        }
        assertEquals("Budget", viewModel.state.value.form.subject)
        assertEquals(Busy.None, viewModel.state.value.busy)
        repository.sendResult = { DataResult.Success(memo("again")) }
        viewModel.dispatch(NewMemoAction.Send, NewMemoAction.ConfirmSend)
        assertEquals("again", viewModel.state.value.sent?.memo?.id?.value)
    }

    @Test
    fun aMemoWhoseOnlyRecipientIsTheSenderIsNotSent() = runTest {
        repository.resolve = { DataResult.Success(emptyList()) }
        val viewModel = viewModel()
        viewModel.fillValidForm(setOf(Me.userNo.value.toString()))
        viewModel.effects.test {
            viewModel.onAction(NewMemoAction.Send)
            assertEquals(NewMemoEffect.ScrollTo(MemoField.To), awaitItem())
        }
        assertEquals(MemoFieldError.RecipientsRequired, viewModel.state.value.errors[MemoField.To])
        assertEquals(MemoOverlay.None, viewModel.state.value.overlay)
    }

    @Test
    fun copiedPeopleAreCountedAmongTheRecipients() = runTest {
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.onAction(NewMemoAction.RecipientsPicked(RecipientList.Cc, setOf("3", "4")))
        viewModel.onAction(NewMemoAction.Send)
        assertEquals(MemoOverlay.SendConfirm(3), viewModel.state.value.overlay)
    }

    @Test
    fun anAutosaveStillWaitingWhenTheMemoIsSentDoesNotBringTheDraftBack() = runTest {
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.onAction(NewMemoAction.Send)
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        viewModel.onAction(NewMemoAction.ConfirmSend)
        // The wait after the last keystroke ends while the memo is still going out.
        pass(2000)
        gate.complete(Unit)
        assertTrue(repository.savedDrafts.isEmpty())
    }

    @Test
    fun aDraftThatCannotBeSavedKeepsTheUserOnTheForm() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(NewMemoAction.SubjectChanged("Budget"))
        repository.failNext = DataError.Offline
        viewModel.effects.test {
            viewModel.onAction(NewMemoAction.KeepDraftAndLeave)
            assertEquals(NewMemoEffect.Failed(DataError.Offline), awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun theUserIsNotOfferedAndCannotBePickedInEitherList() = runTest {
        val vm = viewModel()
        val directory = (vm.state.value.directory as LoadState.Content).value
        assertTrue(directory.people.none { it.userNo == Me.userNo })
        assertTrue(directory.groups.none { Me.userNo.value.toString() in it.memberIds })
        vm.dispatch(
            NewMemoAction.RecipientsPicked(RecipientList.To, setOf("1", "2")),
            NewMemoAction.RecipientsPicked(RecipientList.Cc, setOf("1", "3")),
        )
        assertEquals(listOf(Daniel), vm.state.value.form.to)
        assertEquals(listOf(Grace), vm.state.value.form.cc)
    }

    @Test
    fun anOlderDraftToTheUserLosesThemWhenOpened() = runTest {
        val id = DraftId("old")
        repository.draftStore.value = mapOf(id to MemoForm(to = listOf(Me, Daniel), cc = listOf(Me), subject = "Budget").toDraft(id))
        val vm = viewModel(resume = "old")
        assertEquals(listOf(Daniel), vm.state.value.form.to)
        assertTrue(vm.state.value.form.cc.isEmpty())
    }
}
