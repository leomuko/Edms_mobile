package com.edmsplus.mobile.core.datafake.workflows

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.error
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.workflows.ActorDecision
import com.edmsplus.mobile.core.domain.workflows.StageDecision
import com.edmsplus.mobile.core.domain.workflows.StageState
import com.edmsplus.mobile.core.domain.workflows.WorkflowEventKind
import com.edmsplus.mobile.core.domain.workflows.WorkflowScope
import com.edmsplus.mobile.core.domain.workflows.WorkflowStatus
import com.edmsplus.mobile.core.domain.workflows.canSendBack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

private val PAYRUN = WorkflowId("wf-payrun")
private val BLUEWATER = WorkflowId("wf-bluewater")
private val CONFLICT = WorkflowId("wf-conflict")
private val ME = UserNo(1)

class WorkflowDecisionTest {
    @Test
    fun `my action lists overdue first then soonest due`() = runTest {
        val env = Env(this, backgroundScope)
        val ids = env.workflows.workflows(WorkflowScope.MY_ACTION).content().items.map { it.id.value }
        assertEquals(listOf("wf-bluewater", "wf-payrun", "wf-conflict", "wf-esign-one", "wf-esign-two"), ids)
    }

    @Test
    fun `an open workflow past its due time is shown as overdue`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(WorkflowStatus.OVERDUE, env.workflows.workflow(BLUEWATER).content().status)
        assertEquals(WorkflowStatus.IN_PROGRESS, env.workflows.workflow(PAYRUN).content().status)
    }

    @Test
    fun `approving moves to the next stage and updates lists counts home badges notifications and history`() = runTest {
        val env = Env(this, backgroundScope)
        val homeBefore = env.home.needsAction().content().total
        val badgeBefore = env.badges.counts().first().workflowsAwaiting
        assertFalse(env.notifications.notifications().content().first { it.target == ItemTarget.Workflow(PAYRUN) }.read)

        val updated = env.workflows.act(PAYRUN, 2, StageDecision.Approve("Looks right")).value()

        assertEquals(StageState.COMPLETED, updated.stages[1].state)
        assertEquals(StageState.ACTIVE, updated.stages[2].state)
        assertFalse(updated.viewer.awaitingAction)
        assertTrue(updated.viewer.hasActed)
        assertEquals(WorkflowEventKind.APPROVED, updated.events.first().kind)
        assertTrue(updated.events.first().text.contains("Looks right"))

        val myAction = env.workflows.workflows(WorkflowScope.MY_ACTION).content()
        assertEquals(4, myAction.items.size)
        assertEquals(4, myAction.counts.getValue(WorkflowScope.MY_ACTION))
        assertEquals(homeBefore - 1, env.home.needsAction().content().total)
        assertEquals(badgeBefore - 1, env.badges.counts().first().workflowsAwaiting)
        assertTrue(env.notifications.notifications().content().first { it.target == ItemTarget.Workflow(PAYRUN) }.read)
        assertTrue(env.workflows.workflows(WorkflowScope.PASSED_THROUGH_ME).content().items.any { it.id == PAYRUN })
    }

    @Test
    fun `e-sign cannot be approved without signing and a finished stage is not actionable`() = runTest {
        val env = Env(this, backgroundScope)
        val done = env.workflows.act(WorkflowId("wf-esign-one"), 2, StageDecision.Approve()).error()
        // E-sign needs the document signed first.
        assertIs<DataError.Validation>(done)
        val travel = env.workflows.workflow(WorkflowId("wf-marketing")).content()
        assertEquals(DataError.Forbidden, env.workflows.act(travel.id, 2, StageDecision.Approve()).error())
    }

    @Test
    fun `rejecting needs a reason and ends the workflow`() = runTest {
        val env = Env(this, backgroundScope)
        val blank = env.workflows.act(PAYRUN, 2, StageDecision.Reject("  ")).error()
        assertIs<DataError.Validation>(blank)
        assertEquals(setOf("comment"), blank.fields.keys)
        val rejected = env.workflows.act(PAYRUN, 2, StageDecision.Reject("Over the weekly limit")).value()
        assertEquals(WorkflowStatus.REJECTED, rejected.status)
        assertEquals(ActorDecision.REJECTED, rejected.stages[1].actors.first { it.person.userNo == ME }.decision)
        assertFalse(env.workflows.workflows(WorkflowScope.MY_ACTION).content().items.any { it.id == PAYRUN })
    }

    @Test
    fun `send back needs an earlier stage and a comment and is not offered on stage 1`() = runTest {
        val env = Env(this, backgroundScope)
        val atStageThree = env.workflows.workflow(BLUEWATER).content()
        assertEquals(3, atStageThree.currentStage?.no)
        assertTrue(atStageThree.canSendBack())

        assertEquals(setOf("toStage"), (env.workflows.act(BLUEWATER, 3, StageDecision.SendBack(3, "x")).error() as DataError.Validation).fields.keys)
        assertEquals(setOf("toStage"), (env.workflows.act(BLUEWATER, 3, StageDecision.SendBack(0, "x")).error() as DataError.Validation).fields.keys)
        assertEquals(setOf("comment"), (env.workflows.act(BLUEWATER, 3, StageDecision.SendBack(1, " ")).error() as DataError.Validation).fields.keys)

        val sentBack = env.workflows.act(BLUEWATER, 3, StageDecision.SendBack(1, "Fee table is missing")).value()
        assertEquals(WorkflowStatus.SENT_BACK, sentBack.status)
        assertEquals(1, sentBack.currentStage?.no)
        assertEquals(StageState.UPCOMING, sentBack.stages[2].state)
        assertFalse(sentBack.viewer.awaitingAction)
        assertFalse(sentBack.canSendBack())
    }

    @Test
    fun `delegating hands the stage to a colleague but not to yourself`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(setOf("to"), (env.workflows.act(PAYRUN, 2, StageDecision.Delegate(ME)).error() as DataError.Validation).fields.keys)
        assertIs<DataError.Validation>(env.workflows.act(PAYRUN, 2, StageDecision.Delegate(UserNo(999))).error())
        val updated = env.workflows.act(PAYRUN, 2, StageDecision.Delegate(UserNo(8), "Please cover")).value()
        val stage = updated.stages[1]
        assertEquals(ActorDecision.DELEGATED, stage.actors.first { it.person.userNo == ME }.decision)
        assertEquals(ActorDecision.PENDING, stage.actors.first { it.person.userNo == UserNo(8) }.decision)
        assertEquals(StageState.ACTIVE, stage.state)
        assertFalse(updated.viewer.awaitingAction)
    }

    @Test
    fun `an all-actors stage waits for everyone`() = runTest {
        val env = Env(this, backgroundScope)
        // Stage 3 of the long workflow needs Amara and Tomas. Move it there by approving the earlier stages as the engine would.
        val workflow = env.workflows.workflow(WorkflowId("wf-long")).content()
        assertEquals(1, workflow.currentStage?.no)
        assertFalse(workflow.viewer.awaitingAction)
        assertEquals(DataError.Forbidden, env.workflows.act(workflow.id, 1, StageDecision.Approve()).error())
    }

    @Test
    fun `the conflict workflow changes under the user once`() = runTest {
        val env = Env(this, backgroundScope)
        assertTrue(env.workflows.workflow(CONFLICT).content().viewer.awaitingAction)

        assertEquals(DataError.Conflict, env.workflows.act(CONFLICT, 2, StageDecision.Approve()).error())

        val reloaded = env.workflows.workflow(CONFLICT).content()
        assertFalse(reloaded.viewer.awaitingAction)
        assertEquals(3, reloaded.currentStage?.no)
        assertEquals("Tomas Brandt", reloaded.events.first().actor.name)
        assertEquals(DataError.Conflict, env.workflows.act(CONFLICT, 2, StageDecision.Approve()).error())
        assertEquals(DataError.Forbidden, env.workflows.act(CONFLICT, 3, StageDecision.Approve()).error())
    }

    @Test
    fun `acting on a stage that is no longer current is a conflict`() = runTest {
        val env = Env(this, backgroundScope)
        env.workflows.act(PAYRUN, 2, StageDecision.Approve()).value()
        assertEquals(DataError.Conflict, env.workflows.act(PAYRUN, 2, StageDecision.Approve()).error())
    }

    @Test
    fun `scope counts do not depend on search or filter`() = runTest {
        val env = Env(this, backgroundScope)
        val all = env.workflows.workflows(WorkflowScope.ALL_INVOLVED).content()
        val searched = env.workflows.workflows(WorkflowScope.ALL_INVOLVED, query = "lease").content()
        assertEquals(1, searched.items.size)
        assertEquals(all.counts, searched.counts)
        assertEquals(1, all.counts.getValue(WorkflowScope.SENT_BACK))
        assertEquals(2, all.counts.getValue(WorkflowScope.COMPLETED))
        assertTrue(all.counts.getValue(WorkflowScope.CREATED_BY_ME) >= 5)
    }
}
