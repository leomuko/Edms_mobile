package com.edmsplus.mobile.core.datafake.store

import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.workflows.ActorDecision
import com.edmsplus.mobile.core.domain.workflows.CompletionRule
import com.edmsplus.mobile.core.domain.workflows.StageActor
import com.edmsplus.mobile.core.domain.workflows.StageDecision
import com.edmsplus.mobile.core.domain.workflows.StageState
import com.edmsplus.mobile.core.domain.workflows.Workflow
import com.edmsplus.mobile.core.domain.workflows.WorkflowEvent
import com.edmsplus.mobile.core.domain.workflows.WorkflowEventKind
import com.edmsplus.mobile.core.domain.workflows.WorkflowStage
import com.edmsplus.mobile.core.domain.workflows.WorkflowStatus
import com.edmsplus.mobile.core.domain.workflows.WorkflowType
import com.edmsplus.mobile.core.domain.workflows.WorkflowViewer
import kotlin.time.Instant

/** Fills in what depends on the clock and the user: the OVERDUE status and [WorkflowViewer]. */
internal fun Workflow.derive(now: Instant, me: UserNo): Workflow {
    val derivedStatus = if ((status == WorkflowStatus.PENDING || status == WorkflowStatus.IN_PROGRESS) && dueAt?.let { it < now } == true) WorkflowStatus.OVERDUE else status
    val current = stages.firstOrNull { it.state == StageState.ACTIVE }
    val awaiting = derivedStatus.isOpen && current?.actors?.any { it.person.userNo == me && it.decision == ActorDecision.PENDING } == true
    val acted = stages.any { s -> s.actors.any { it.person.userNo == me && it.decision != ActorDecision.PENDING } }
    return copy(status = derivedStatus, viewer = WorkflowViewer(awaiting, owner.userNo == me, acted))
}

internal fun Workflow.isInvolved(me: UserNo) = owner.userNo == me || stages.any { s -> s.actors.any { it.person.userNo == me } }

private fun List<WorkflowStage>.mapStage(no: Int, change: (WorkflowStage) -> WorkflowStage) = map { if (it.no == no) change(it) else it }

private fun WorkflowStage.decide(who: UserNo, decision: ActorDecision, comment: String?, now: Instant) =
    copy(actors = actors.map { if (it.person.userNo == who && it.decision == ActorDecision.PENDING) it.copy(decision = decision, decidedAt = now, comment = comment) else it })

private fun WorkflowStage.isSatisfied(): Boolean {
    val live = actors.filter { it.decision != ActorDecision.DELEGATED }
    val approving = { a: StageActor -> a.decision == ActorDecision.APPROVED || a.decision == ActorDecision.SIGNED }
    return when (completionRule) {
        CompletionRule.ANY -> live.any(approving)
        CompletionRule.ALL -> live.isNotEmpty() && live.all(approving)
    }
}

/**
 * Applies [decision] by [actor] on the active stage [stageNo] and returns the stored workflow. The caller has
 * already checked that it is the actor's turn and that the decision is valid.
 */
internal fun Workflow.applyDecision(stageNo: Int, decision: StageDecision, actor: Person, delegate: Person?, now: Instant, eventId: String): Workflow {
    val stage = stages.first { it.no == stageNo }
    val comment = decision.comment?.trim()?.ifEmpty { null }
    fun event(kind: WorkflowEventKind, text: String) =
        WorkflowEvent(eventId, now, actor, kind, text + (comment?.let { " - $it" } ?: ""))

    return when (decision) {
        is StageDecision.Approve -> {
            val signed = type == WorkflowType.ESIGN
            val decided = stages.mapStage(stageNo) { it.decide(actor.userNo, if (signed) ActorDecision.SIGNED else ActorDecision.APPROVED, comment, now) }
            val after = decided.first { it.no == stageNo }
            val logged = events.let { listOf(event(if (signed) WorkflowEventKind.SIGNED else WorkflowEventKind.APPROVED, (if (signed) "signed" else "approved") + " stage $stageNo: ${stage.name}")) + it }
            if (!after.isSatisfied()) {
                copy(stages = decided, status = WorkflowStatus.IN_PROGRESS, events = logged)
            } else {
                val completed = decided.mapStage(stageNo) { it.copy(state = StageState.COMPLETED) }
                val next = completed.firstOrNull { it.no == stageNo + 1 }
                if (next != null) {
                    copy(stages = completed.mapStage(next.no) { it.copy(state = StageState.ACTIVE, startedAt = now) }, status = WorkflowStatus.IN_PROGRESS, events = logged)
                } else {
                    copy(stages = completed, status = WorkflowStatus.COMPLETED, events = listOf(WorkflowEvent("$eventId-done", now, owner, WorkflowEventKind.COMPLETED, "workflow completed")) + logged)
                }
            }
        }
        is StageDecision.Reject -> copy(
            stages = stages.mapStage(stageNo) { it.decide(actor.userNo, ActorDecision.REJECTED, comment, now).copy(state = StageState.REJECTED) },
            status = WorkflowStatus.REJECTED,
            events = listOf(event(WorkflowEventKind.REJECTED, "rejected stage $stageNo: ${stage.name}")) + events,
        )
        is StageDecision.SendBack -> copy(
            stages = stages.map { s ->
                when {
                    s.no < decision.toStage -> s
                    else -> s.copy(
                        state = if (s.no == decision.toStage) StageState.ACTIVE else StageState.UPCOMING,
                        startedAt = if (s.no == decision.toStage) now else null,
                        actors = s.actors.filter { it.decision != ActorDecision.DELEGATED }.map { it.copy(decision = ActorDecision.PENDING, decidedAt = null, comment = null) },
                    )
                }
            },
            status = WorkflowStatus.SENT_BACK,
            events = listOf(event(WorkflowEventKind.SENT_BACK, "sent it back to stage ${decision.toStage}")) + events,
        )
        is StageDecision.Delegate -> if (delegate == null) this else copy(
            stages = stages.mapStage(stageNo) { s ->
                val handedOver = s.decide(actor.userNo, ActorDecision.DELEGATED, comment, now)
                handedOver.copy(actors = handedOver.actors + StageActor(delegate, ActorDecision.PENDING, null, null))
            },
            events = listOf(event(WorkflowEventKind.DELEGATED, "delegated stage $stageNo to ${delegate.name}")) + events,
        )
    }
}
