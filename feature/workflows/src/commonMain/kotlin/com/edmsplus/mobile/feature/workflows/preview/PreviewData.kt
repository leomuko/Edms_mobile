package com.edmsplus.mobile.feature.workflows.preview

import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.workflows.ActorDecision
import com.edmsplus.mobile.core.domain.workflows.CompletionRule
import com.edmsplus.mobile.core.domain.workflows.StageActor
import com.edmsplus.mobile.core.domain.workflows.StageState
import com.edmsplus.mobile.core.domain.workflows.Workflow
import com.edmsplus.mobile.core.domain.workflows.WorkflowAttachment
import com.edmsplus.mobile.core.domain.workflows.WorkflowEvent
import com.edmsplus.mobile.core.domain.workflows.WorkflowEventKind
import com.edmsplus.mobile.core.domain.workflows.WorkflowPriority
import com.edmsplus.mobile.core.domain.workflows.WorkflowStage
import com.edmsplus.mobile.core.domain.workflows.WorkflowStatus
import com.edmsplus.mobile.core.domain.workflows.WorkflowType
import com.edmsplus.mobile.core.domain.workflows.WorkflowViewer
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/** Small invented samples for previews. */
internal object PreviewData {
    val me = person(1, "Amara Okello")
    val owner = person(2, "Daniel Mwangi")
    private val reviewer = person(3, "Zainab Idowu")

    private fun person(no: Long, name: String) =
        Person(UserNo(no), name, "user$no@example.com", "Analyst", "Finance", DepartmentId(1), no.toInt())

    fun workflow(type: WorkflowType = WorkflowType.APPROVAL): Workflow {
        val now = Clock.System.now()
        val stages = listOf(
            WorkflowStage(1, "Budget review", 48, CompletionRule.ANY, StageState.COMPLETED, listOf(StageActor(reviewer, ActorDecision.APPROVED, now - 2.days, "Numbers match.")), now - 3.days),
            WorkflowStage(2, "Finance sign-off", 24, CompletionRule.ALL, StageState.ACTIVE, listOf(StageActor(me, ActorDecision.PENDING, null, null)), now - 1.days),
            WorkflowStage(3, "Director approval", 48, CompletionRule.ANY, StageState.UPCOMING, emptyList(), null),
        )
        return Workflow(
            id = WorkflowId("preview"),
            reference = "WF-0142",
            title = "Office lease renewal for the second floor",
            type = type,
            status = WorkflowStatus.IN_PROGRESS,
            priority = WorkflowPriority.HIGH,
            department = "Finance",
            owner = owner,
            createdAt = now - 3.days,
            dueAt = now + 5.hours,
            description = "Renew the lease for a further three years at the agreed rate, including the parking allocation.",
            stages = stages,
            attachments = listOf(
                WorkflowAttachment(Attachment(FileId("f1"), "Lease agreement.pdf", FileKind.PDF, 482_000), needsSignature = type == WorkflowType.ESIGN, signed = false),
                WorkflowAttachment(Attachment(FileId("f2"), "Rate comparison.xlsx", FileKind.EXCEL, 61_000), needsSignature = false, signed = false),
            ),
            events = listOf(WorkflowEvent("e1", now - 2.days, reviewer, WorkflowEventKind.APPROVED, "approved at stage 1: Budget review")),
            viewer = WorkflowViewer(awaitingAction = true, isOwner = false, hasActed = false),
        )
    }
}
