package com.edmsplus.mobile.core.datafake.store

import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.core.domain.home.ActionBucket
import com.edmsplus.mobile.core.domain.home.ActionRequired
import com.edmsplus.mobile.core.domain.home.NeedsActionItem
import com.edmsplus.mobile.core.domain.home.NeedsActionKind
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.domain.workflows.WorkflowType
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** What "needs action" means everywhere: Home, badges, the Memos "Needs action" chip. */
internal fun World.needsAction(now: Instant, startOfToday: Instant): List<NeedsActionItem> {
    val me = me?.userNo ?: return emptyList()
    val tomorrow = startOfToday + 1.days
    fun bucket(due: Instant?) = when {
        due == null -> ActionBucket.LATER
        due < now -> ActionBucket.OVERDUE
        due < tomorrow -> ActionBucket.TODAY
        else -> ActionBucket.LATER
    }
    val workflows = ws.workflows.map { it.derive(now, me) }.filter { it.viewer.awaitingAction }.map {
        NeedsActionItem(
            "wf:${it.id.value}", NeedsActionKind.WORKFLOW, it.title, it.owner.name, it.department, it.dueAt,
            if (it.type == WorkflowType.ESIGN) ActionRequired.SIGN else ActionRequired.APPROVE, bucket(it.dueAt), ItemTarget.Workflow(it.id),
        )
    }
    val memos = ws.memos.filter { it.needsAction }.map {
        NeedsActionItem(
            "memo:${it.id.value}", NeedsActionKind.MEMO, it.subject, it.sender.name, it.sender.department, it.responseDueAt,
            if (it.requiredResponse == RequiredResponse.FEEDBACK) ActionRequired.REPLY else ActionRequired.ACKNOWLEDGE, bucket(it.responseDueAt), ItemTarget.Memo(it.id),
        )
    }
    val letters = ws.letters.filter { it.needsAction }.map {
        NeedsActionItem("letter:${it.id.value}", NeedsActionKind.LETTER, it.subject, it.from.name, it.from.organization, it.expiresAt, ActionRequired.ACKNOWLEDGE, bucket(it.expiresAt), ItemTarget.Letter(it.id))
    }
    val circulars = ws.circulars.filter { it.needsAction }.map {
        NeedsActionItem("circular:${it.id.value}", NeedsActionKind.CIRCULAR, it.subject, it.sender.name, it.sender.department, it.expiresAt, ActionRequired.ACKNOWLEDGE, bucket(it.expiresAt), ItemTarget.Circular(it.id))
    }
    return (workflows + memos + letters + circulars).sortedBy { it.dueAt ?: Instant.DISTANT_FUTURE }
}

/** Past due. All-day tasks are late only once their day is over. */
internal fun Task.isOverdue(now: Instant, startOfToday: Instant): Boolean {
    val due = dueAt ?: return false
    return !isDone && if (allDay) due < startOfToday else due < now
}

internal fun Task.isAssignedTo(me: UserNo) = assignees.any { it.userNo == me }
