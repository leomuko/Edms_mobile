package com.edmsplus.mobile.feature.workflows.detail

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.workflows.StageDecision
import com.edmsplus.mobile.core.domain.workflows.canSendBack
import com.edmsplus.mobile.feature.workflows.COLLEAGUE
import com.edmsplus.mobile.feature.workflows.FakeDirectory
import com.edmsplus.mobile.feature.workflows.FakeSession
import com.edmsplus.mobile.feature.workflows.FakeWorkflows
import com.edmsplus.mobile.feature.workflows.ME
import com.edmsplus.mobile.feature.workflows.workflow
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class WorkflowDetailViewModelTest {
    private val repo = FakeWorkflows(workflow(stages = 3, currentStage = 2))

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = WorkflowDetailViewModel(repo.items.value.first().id, repo, FakeDirectory(), FakeSession())

    @Test
    fun `approve sends the current stage and shows the done state`() = runTest {
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Approve))
        vm.onAction(WorkflowDetailAction.CommentChanged("  Looks fine  "))
        vm.effects.test {
            vm.onAction(WorkflowDetailAction.Submit)
            assertEquals(WorkflowDetailEffect.ShowMessage(DetailMessage.Approved), awaitItem())
        }
        assertEquals(listOf<Pair<Int, StageDecision>>(2 to StageDecision.Approve("Looks fine")), repo.actCalls)
        assertEquals(SheetStatus.Done, vm.state.value.sheet?.status)
    }

    @Test
    fun `an approval without a comment sends no comment`() = runTest {
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Approve))
        vm.onAction(WorkflowDetailAction.Submit)
        assertEquals(StageDecision.Approve(null), repo.actCalls.single().second)
    }

    @Test
    fun `reject needs a reason and nothing is sent without one`() = runTest {
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Reject))
        vm.onAction(WorkflowDetailAction.CommentChanged("   "))
        vm.onAction(WorkflowDetailAction.Submit)

        assertTrue(repo.actCalls.isEmpty())
        assertTrue("comment" in vm.state.value.sheet!!.fieldErrors)
        assertEquals(SheetStatus.Editing, vm.state.value.sheet?.status)

        // Once an error is shown it clears as soon as the text is fixed.
        vm.onAction(WorkflowDetailAction.CommentChanged("Over budget"))
        assertTrue(vm.state.value.sheet!!.fieldErrors.isEmpty())
        vm.onAction(WorkflowDetailAction.Submit)
        assertEquals(StageDecision.Reject("Over budget"), repo.actCalls.single().second)
    }

    @Test
    fun `send back needs an earlier stage and a comment`() = runTest {
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.SendBack))
        vm.onAction(WorkflowDetailAction.Submit)
        assertEquals(setOf("toStage", "comment"), vm.state.value.sheet!!.fieldErrors.keys)

        // Stage 2 is the current stage, so it is not "earlier".
        vm.onAction(WorkflowDetailAction.SendBackStageSelected(2))
        vm.onAction(WorkflowDetailAction.CommentChanged("Please revise the budget"))
        assertTrue("toStage" in vm.state.value.sheet!!.fieldErrors)
        assertTrue(repo.actCalls.isEmpty())

        vm.onAction(WorkflowDetailAction.SendBackStageSelected(1))
        vm.onAction(WorkflowDetailAction.Submit)
        assertEquals(StageDecision.SendBack(1, "Please revise the budget"), repo.actCalls.single().second)
    }

    @Test
    fun `send back is not possible on the first stage`() = runTest {
        repo.current.value = LoadState.Content(workflow(stages = 3, currentStage = 1))
        assertFalse(workflow(stages = 3, currentStage = 1).canSendBack())
        assertTrue(workflow(stages = 3, currentStage = 2).canSendBack())

        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.SendBack))
        vm.onAction(WorkflowDetailAction.SendBackStageSelected(1))
        vm.onAction(WorkflowDetailAction.CommentChanged("Redo"))
        vm.onAction(WorkflowDetailAction.Submit)
        assertTrue(repo.actCalls.isEmpty())
        assertTrue("toStage" in vm.state.value.sheet!!.fieldErrors)
    }

    @Test
    fun `delegate needs a colleague and cannot be yourself`() = runTest {
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Delegate))
        vm.onAction(WorkflowDetailAction.Submit)
        assertTrue("to" in vm.state.value.sheet!!.fieldErrors)

        vm.onAction(WorkflowDetailAction.DelegateSelected(ME.userNo))
        vm.onAction(WorkflowDetailAction.Submit)
        assertTrue("to" in vm.state.value.sheet!!.fieldErrors)
        assertTrue(repo.actCalls.isEmpty())

        vm.onAction(WorkflowDetailAction.DelegateSelected(COLLEAGUE.userNo))
        vm.onAction(WorkflowDetailAction.CommentChanged("On leave"))
        vm.onAction(WorkflowDetailAction.Submit)
        assertEquals(StageDecision.Delegate(COLLEAGUE.userNo, "On leave"), repo.actCalls.single().second)
    }

    @Test
    fun `a second tap while the request runs sends nothing more`() = runTest {
        repo.actGate = CompletableDeferred()
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Approve))
        vm.onAction(WorkflowDetailAction.Submit)
        vm.onAction(WorkflowDetailAction.Submit)
        vm.onAction(WorkflowDetailAction.Submit)
        assertEquals(1, repo.actCalls.size)
        assertEquals(SheetStatus.Submitting, vm.state.value.sheet?.status)

        // The sheet cannot be closed or edited while it is sending.
        vm.onAction(WorkflowDetailAction.DismissSheet)
        vm.onAction(WorkflowDetailAction.CommentChanged("late"))
        assertEquals("", vm.state.value.sheet?.comment)
        repo.actGate?.complete(Unit)
    }

    @Test
    fun `a conflict keeps what was typed and offers reload`() = runTest {
        repo.actResults += DataResult.Failure(DataError.Conflict)
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Reject))
        vm.onAction(WorkflowDetailAction.CommentChanged("Not within policy"))
        vm.onAction(WorkflowDetailAction.Submit)

        val sheet = vm.state.value.sheet!!
        assertEquals(SheetStatus.Failed(SubmitFailure.Conflict), sheet.status)
        assertEquals("Not within policy", sheet.comment)
    }

    @Test
    fun `reload when the user can no longer act keeps the typed text on screen and sends nothing more`() = runTest {
        repo.actResults += DataResult.Failure(DataError.Conflict)
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Reject))
        vm.onAction(WorkflowDetailAction.CommentChanged("Over budget"))
        vm.onAction(WorkflowDetailAction.Submit)
        // The other approver's decision arrives through the live workflow.
        repo.current.value = LoadState.Content(workflow(currentStage = 3, awaiting = false))

        vm.effects.test {
            vm.onAction(WorkflowDetailAction.Reload)
            assertEquals(WorkflowDetailEffect.ShowMessage(DetailMessage.Reloaded), awaitItem())
        }
        val sheet = vm.state.value.sheet!!
        assertEquals(SheetStatus.Closed, sheet.status)
        assertEquals("Over budget", sheet.comment)
        assertFalse(sheet.isStale((vm.state.value.workflow as LoadState.Content).value))

        vm.onAction(WorkflowDetailAction.CommentChanged("changed"))
        vm.onAction(WorkflowDetailAction.Submit)
        assertEquals("Over budget", vm.state.value.sheet?.comment)
        assertEquals(1, repo.actCalls.size)
        vm.onAction(WorkflowDetailAction.DismissSheet)
        assertNull(vm.state.value.sheet)
    }

    @Test
    fun `reload keeps the sheet and the text when the user can still act`() = runTest {
        repo.actResults += DataResult.Failure(DataError.Conflict)
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Reject))
        vm.onAction(WorkflowDetailAction.CommentChanged("Too high"))
        vm.onAction(WorkflowDetailAction.Submit)
        vm.onAction(WorkflowDetailAction.Reload)

        val sheet = vm.state.value.sheet!!
        assertEquals(SheetStatus.Editing, sheet.status)
        assertEquals("Too high", sheet.comment)
    }

    @Test
    fun `forbidden and offline failures keep the text and can be retried`() = runTest {
        repo.actResults += DataResult.Failure(DataError.Forbidden)
        repo.actResults += DataResult.Failure(DataError.Offline)
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Reject))
        vm.onAction(WorkflowDetailAction.CommentChanged("Duplicate request"))

        vm.onAction(WorkflowDetailAction.Submit)
        assertEquals(SheetStatus.Failed(SubmitFailure.Forbidden), vm.state.value.sheet?.status)
        assertEquals("Duplicate request", vm.state.value.sheet?.comment)

        vm.onAction(WorkflowDetailAction.Submit)
        assertEquals(SheetStatus.Failed(SubmitFailure.Offline), vm.state.value.sheet?.status)
        assertEquals("Duplicate request", vm.state.value.sheet?.comment)

        vm.onAction(WorkflowDetailAction.Submit)
        assertEquals(SheetStatus.Done, vm.state.value.sheet?.status)
        assertEquals(3, repo.actCalls.size)
    }

    @Test
    fun `closing a sheet keeps its text for the next time until the decision is recorded`() = runTest {
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Reject))
        vm.onAction(WorkflowDetailAction.CommentChanged("Half written"))
        vm.onAction(WorkflowDetailAction.DismissSheet)
        assertNull(vm.state.value.sheet)

        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Reject))
        assertEquals("Half written", vm.state.value.sheet?.comment)

        vm.onAction(WorkflowDetailAction.Submit)
        vm.onAction(WorkflowDetailAction.DismissSheet)
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Reject))
        assertEquals("", vm.state.value.sheet?.comment)
    }

    @Test
    fun `description and history expansion are remembered in the state`() = runTest {
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.ToggleDescription)
        assertTrue(vm.state.value.descriptionExpanded)
        vm.onAction(WorkflowDetailAction.ShowAllHistory)
        assertTrue(vm.state.value.historyExpanded)
    }

    @Test
    fun `an unknown user number is never offered as a delegate`() {
        assertEquals(StageDecision.Delegate(UserNo(0), null), DecisionSheetState(DecisionKind.Delegate, stageNo = 2).toDecision())
        assertIs<StageDecision.SendBack>(DecisionSheetState(DecisionKind.SendBack, stageNo = 2).toDecision())
    }

    @Test
    fun `the sheet is pinned to the stage it opened on, so a moved workflow is never acted on at the new stage`() = runTest {
        repo.actResults += DataResult.Failure(DataError.Conflict)
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Approve))
        assertEquals(2, vm.state.value.sheet?.stageNo)

        // Another approver acts: the live workflow is now on stage 3.
        repo.current.value = LoadState.Content(workflow(currentStage = 3))
        val sheet = vm.state.value.sheet!!
        assertTrue(sheet.isStale((vm.state.value.workflow as LoadState.Content).value))

        vm.onAction(WorkflowDetailAction.Submit)
        assertEquals(listOf(2), repo.actCalls.map { it.first })
        assertEquals(SheetStatus.Failed(SubmitFailure.Conflict), vm.state.value.sheet?.status)
    }

    @Test
    fun `reload re-pins the new stage and keeps the text`() = runTest {
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Reject))
        vm.onAction(WorkflowDetailAction.CommentChanged("Not within policy"))
        repo.current.value = LoadState.Content(workflow(currentStage = 3))

        vm.onAction(WorkflowDetailAction.Reload)

        val sheet = vm.state.value.sheet!!
        assertEquals(3, sheet.stageNo)
        assertEquals("Not within policy", sheet.comment)
        vm.onAction(WorkflowDetailAction.Submit)
        assertEquals(3, repo.actCalls.single().first)
    }

    @Test
    fun `reload drops a send back target that is not valid for the new stage`() = runTest {
        repo.current.value = LoadState.Content(workflow(stages = 4, currentStage = 3))
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.SendBack))
        vm.onAction(WorkflowDetailAction.SendBackStageSelected(2))
        vm.onAction(WorkflowDetailAction.CommentChanged("Redo"))
        assertEquals(listOf(1, 2), vm.state.value.sheet!!.sendBackOptions.map { it.no })

        // The workflow was sent back to stage 2 meanwhile, so stage 2 is current and no longer "earlier".
        repo.current.value = LoadState.Content(workflow(stages = 4, currentStage = 2))
        vm.onAction(WorkflowDetailAction.Reload)

        val sheet = vm.state.value.sheet!!
        assertEquals(2, sheet.stageNo)
        assertNull(sheet.sendBackTo)
        assertEquals(listOf(1), sheet.sendBackOptions.map { it.no })
        assertEquals("Redo", sheet.comment)
    }

    @Test
    fun `a draft reopened later is pinned to the stage that is current then`() = runTest {
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Reject))
        vm.onAction(WorkflowDetailAction.CommentChanged("Half written"))
        vm.onAction(WorkflowDetailAction.DismissSheet)
        repo.current.value = LoadState.Content(workflow(currentStage = 3))

        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Reject))
        assertEquals(3, vm.state.value.sheet?.stageNo)
        assertEquals("Half written", vm.state.value.sheet?.comment)
    }

    @Test
    fun `a sheet that recorded its decision is not stale when the workflow moves on`() = runTest {
        val vm = viewModel()
        vm.onAction(WorkflowDetailAction.OpenSheet(DecisionKind.Approve))
        vm.onAction(WorkflowDetailAction.Submit)
        repo.current.value = LoadState.Content(workflow(currentStage = 3, awaiting = false))
        assertFalse(vm.state.value.sheet!!.isStale((vm.state.value.workflow as LoadState.Content).value))
    }
}
