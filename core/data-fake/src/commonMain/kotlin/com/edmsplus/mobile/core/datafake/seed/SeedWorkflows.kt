package com.edmsplus.mobile.core.datafake.seed

import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.documents.ItemPermissions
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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Files that belong to a memo, letter or workflow rather than to a folder. */
internal class AttachmentPool(private val now: Instant, private val roster: Roster) {
    val files = mutableListOf<FileItem>()
    private var counter = 0

    fun add(name: String, bytes: Long, by: Person = roster.me, ageDays: Int = 3, id: String? = null): Attachment {
        val fileId = FileId(id ?: "att-${(++counter).toString().padStart(3, '0')}")
        val at = now - ageDays.days
        files += FileItem(fileId, name, FileKind.fromFileName(name), bytes, null, at, at, by, by, 1, ItemPermissions.Viewer)
        return Attachment(fileId, name, FileKind.fromFileName(name), bytes)
    }
}

internal class WorkflowSeedResult(val workflows: List<Workflow>, val conflicts: Set<WorkflowId>)

internal object SeedWorkflows {
    const val PAYRUN = "wf-payrun"
    const val OVERDUE = "wf-bluewater"
    const val ESIGN_ONE = "wf-esign-one"
    const val ESIGN_TWO = "wf-esign-two"
    const val CONFLICT = "wf-conflict"
    const val TRAVEL = "wf-travel"
    const val SENT_BACK = "wf-leave"
    const val LONG_TITLE = "wf-long"
    val CONFLICT_ID = WorkflowId(CONFLICT)

    private val noViewer = WorkflowViewer(awaitingAction = false, isOwner = false, hasActed = false)

    private fun actor(p: Person, d: ActorDecision = ActorDecision.PENDING, at: Instant? = null, c: String? = null) = StageActor(p, d, at, c)

    private fun stage(
        no: Int,
        name: String,
        state: StageState,
        started: Instant?,
        vararg actors: StageActor,
        sla: Int = 48,
        rule: CompletionRule = CompletionRule.ANY,
    ) = WorkflowStage(no, name, sla, rule, state, actors.toList(), started)

    fun northwind(now: Instant, r: Roster, pool: AttachmentPool): WorkflowSeedResult {
        val me = r.me
        fun ago(d: Duration) = now - d
        fun wf(
            id: String,
            ref: String,
            title: String,
            type: WorkflowType,
            status: WorkflowStatus,
            priority: WorkflowPriority,
            dept: String,
            owner: Person,
            created: Instant,
            due: Instant?,
            desc: String,
            stages: List<WorkflowStage>,
            attachments: List<WorkflowAttachment> = emptyList(),
        ) = Workflow(WorkflowId(id), ref, title, type, status, priority, dept, owner, created, due, desc, stages, attachments, events(owner, created, status, stages, now), noViewer)
        fun doc(name: String, bytes: Long, owner: Person, sign: Boolean = false) = WorkflowAttachment(pool.add(name, bytes, owner), sign, false)

        val list = listOf(
            wf(
                PAYRUN, "WF-2026-0412", "Payment Run Authorisation: Friday Batch", WorkflowType.APPROVAL, WorkflowStatus.IN_PROGRESS, WorkflowPriority.HIGH,
                "Finance", r["Grace"], ago(2.days), now + 5.minutes,
                "Authorise the supplier payment batch for Friday. The total is within the weekly limit and every invoice has a matched purchase order.",
                listOf(
                    stage(1, "Preparation check", StageState.COMPLETED, ago(2.days), actor(r["Lena"], ActorDecision.APPROVED, ago(1.days), "Totals reconciled to the ledger.")),
                    stage(2, "Operations sign-off", StageState.ACTIVE, ago(1.days), actor(me), sla = 24),
                    stage(3, "Finance director", StageState.UPCOMING, null, actor(r["Daniel"])),
                ),
                listOf(doc("Payment Run Summary.xlsx", 88_200, r["Grace"]), doc("Supplier Remittance List.pdf", 312_000, r["Grace"])),
            ),
            wf(
                OVERDUE, "WF-2026-0371", "Supplier Contract Renewal: Bluewater Facilities", WorkflowType.APPROVAL, WorkflowStatus.PENDING, WorkflowPriority.MEDIUM,
                "Procurement", r["Zainab"], ago(24.days), ago(21.days),
                "Renew the facilities services agreement for twelve months on the existing scope with a quarterly review meeting.",
                listOf(
                    stage(1, "Procurement review", StageState.COMPLETED, ago(24.days), actor(r["Zainab"], ActorDecision.APPROVED, ago(23.days))),
                    stage(2, "Legal review", StageState.COMPLETED, ago(23.days), actor(r["Priya"], ActorDecision.APPROVED, ago(20.days), "Clause 7 now caps liability. Fine to proceed.")),
                    stage(3, "Operations approval", StageState.ACTIVE, ago(20.days), actor(me), actor(r["Tomas"]), sla = 72),
                    stage(4, "Finance approval", StageState.UPCOMING, null, actor(r["Hassan"])),
                ),
                listOf(
                    doc("Bluewater Renewal Proposal.pdf", 1_420_000, r["Zainab"]), doc("Service Level Schedule.docx", 96_000, r["Zainab"]),
                    doc("Fee Comparison.xlsx", 51_000, r["Peter"]), doc("Insurance Certificate.pdf", 240_000, r["Zainab"]),
                    doc("Site Inspection Photo.png", 4_979, r["Elena"]), doc("Legal Review Notes.docx", 38_000, r["Priya"]),
                ),
            ),
            wf(
                ESIGN_ONE, "WF-2026-0430", "Consultancy Agreement: Brightpath Advisory", WorkflowType.ESIGN, WorkflowStatus.IN_PROGRESS, WorkflowPriority.MEDIUM,
                "Legal", r["Priya"], ago(3.days), now + 2.days,
                "Sign the six-month advisory agreement with Brightpath Advisory. Legal has already reviewed the terms.",
                listOf(
                    stage(1, "Legal check", StageState.COMPLETED, ago(3.days), actor(r["Aisha"], ActorDecision.APPROVED, ago(2.days))),
                    stage(2, "Signature", StageState.ACTIVE, ago(2.days), actor(me)),
                ),
                listOf(doc("Consultancy Agreement.pdf", 11_283, r["Priya"], sign = true)),
            ),
            wf(
                ESIGN_TWO, "WF-2026-0433", "Vendor Onboarding Pack: Harbourline Couriers", WorkflowType.ESIGN, WorkflowStatus.IN_PROGRESS, WorkflowPriority.LOW,
                "Procurement", r["Peter"], ago(2.days), now + 4.days,
                "Two documents need your signature before Harbourline Couriers can be added to the approved vendor list.",
                listOf(
                    stage(1, "Procurement check", StageState.COMPLETED, ago(2.days), actor(r["Zainab"], ActorDecision.APPROVED, ago(1.days))),
                    stage(2, "Signature", StageState.ACTIVE, ago(1.days), actor(me)),
                ),
                listOf(
                    doc("Master Services Agreement.pdf", 11_283, r["Peter"], sign = true),
                    doc("Data Processing Addendum.pdf", 2_407, r["Peter"], sign = true),
                    doc("Supplier Questionnaire.docx", 54_000, r["Peter"]),
                ),
            ),
            wf(
                CONFLICT, "WF-2026-0440", "Equipment Purchase PO-2217", WorkflowType.APPROVAL, WorkflowStatus.IN_PROGRESS, WorkflowPriority.HIGH,
                "Operations", r["Elena"], ago(1.days), now + 1.days,
                "Replace four warehouse scanners. Quote attached. Either operations approver may approve; this item is seeded to change while it is open.",
                listOf(
                    stage(1, "Facilities check", StageState.COMPLETED, ago(1.days), actor(r["Joseph"], ActorDecision.APPROVED, ago(20.hours))),
                    stage(2, "Operations approval", StageState.ACTIVE, ago(20.hours), actor(me), actor(r["Tomas"])),
                    stage(3, "Finance approval", StageState.UPCOMING, null, actor(r["Hassan"])),
                ),
                listOf(doc("PO-2217 Equipment.pdf", 244_000, r["Elena"])),
            ),
            wf(
                TRAVEL, "WF-2026-0425", "Travel Request: Nairobi Logistics Conference", WorkflowType.APPROVAL, WorkflowStatus.IN_PROGRESS, WorkflowPriority.LOW,
                "Operations", me, ago(4.days), now + 6.days,
                "Three days at the East Africa logistics conference. Estimated cost is within the department travel budget.",
                listOf(
                    stage(1, "Line manager", StageState.COMPLETED, ago(4.days), actor(r["Tomas"], ActorDecision.APPROVED, ago(3.days), "Approved. Good use of the budget.")),
                    stage(2, "Finance", StageState.ACTIVE, ago(3.days), actor(r["Daniel"])),
                ),
                listOf(doc("Conference Agenda.pdf", 420_000, me), doc("Cost Estimate.xlsx", 31_000, me)),
            ),
            wf(
                SENT_BACK, "WF-2026-0402", "Annual Leave Policy Change", WorkflowType.APPROVAL, WorkflowStatus.SENT_BACK, WorkflowPriority.MEDIUM,
                "Human Resources", me, ago(9.days), now + 10.days,
                "Increase carry-over from five to eight days and add a request window in November.",
                listOf(
                    stage(1, "HR review", StageState.ACTIVE, ago(2.days), actor(r["Mariam"])),
                    stage(2, "Legal review", StageState.UPCOMING, null, actor(r["Priya"])),
                    stage(3, "COO approval", StageState.UPCOMING, null, actor(r["Tomas"])),
                ),
                listOf(doc("Annual Leave Policy (draft).docx", 69_800, me)),
            ),
            wf(
                "wf-lease", "WF-2026-0310", "Office Lease Renewal: Riverton", WorkflowType.APPROVAL, WorkflowStatus.COMPLETED, WorkflowPriority.HIGH,
                "Operations", r["Elena"], ago(40.days), ago(20.days),
                "Renew the Riverton head office lease for three years.",
                listOf(
                    stage(1, "Facilities", StageState.COMPLETED, ago(40.days), actor(r["Elena"], ActorDecision.APPROVED, ago(38.days))),
                    stage(2, "Operations approval", StageState.COMPLETED, ago(38.days), actor(me, ActorDecision.APPROVED, ago(33.days), "Terms match the board brief.")),
                    stage(3, "Finance approval", StageState.COMPLETED, ago(33.days), actor(r["Hassan"], ActorDecision.APPROVED, ago(30.days))),
                ),
                listOf(doc("Lease Renewal Terms.pdf", 1_100_000, r["Elena"])),
            ),
            wf(
                "wf-newhire", "WF-2026-0388", "New Hire Equipment Request", WorkflowType.APPROVAL, WorkflowStatus.COMPLETED, WorkflowPriority.LOW,
                "IT", me, ago(18.days), ago(10.days),
                "Laptop and monitor for the new procurement officer.",
                listOf(
                    stage(1, "IT check", StageState.COMPLETED, ago(18.days), actor(r["Joseph"], ActorDecision.APPROVED, ago(17.days))),
                    stage(2, "Finance", StageState.COMPLETED, ago(17.days), actor(r["Daniel"], ActorDecision.APPROVED, ago(15.days))),
                ),
            ),
            wf(
                "wf-licence", "WF-2026-0395", "Software Licence Renewal: Design Suite", WorkflowType.APPROVAL, WorkflowStatus.REJECTED, WorkflowPriority.MEDIUM,
                "IT", me, ago(14.days), ago(6.days),
                "Renew twelve seats of the design suite.",
                listOf(
                    stage(1, "IT check", StageState.COMPLETED, ago(14.days), actor(r["Kofi"], ActorDecision.APPROVED, ago(13.days))),
                    stage(2, "Finance", StageState.REJECTED, ago(13.days), actor(r["Daniel"], ActorDecision.REJECTED, ago(11.days), "Usage is below the licence threshold. Reduce to six seats.")),
                ),
                listOf(doc("Licence Quote.pdf", 150_000, me)),
            ),
            wf(
                "wf-draft", "WF-2026-0444", "Draft: Data Retention Schedule", WorkflowType.APPROVAL, WorkflowStatus.DRAFT, WorkflowPriority.LOW,
                "Legal", me, ago(1.hours), null,
                "Schedule of how long each record class is kept. Not yet submitted.",
                listOf(
                    stage(1, "Legal review", StageState.UPCOMING, null, actor(r["Aisha"])),
                    stage(2, "COO approval", StageState.UPCOMING, null, actor(r["Tomas"])),
                ),
            ),
            wf(
                "wf-audit", "WF-2026-0361", "Warehouse Safety Audit Sign-off", WorkflowType.ESIGN, WorkflowStatus.CANCELLED, WorkflowPriority.MEDIUM,
                "Operations", r["Joseph"], ago(30.days), ago(25.days),
                "Cancelled because the audit date moved to January.",
                listOf(
                    stage(1, "Safety officer", StageState.COMPLETED, ago(30.days), actor(r["Elena"], ActorDecision.APPROVED, ago(29.days))),
                    stage(2, "Signature", StageState.UPCOMING, null, actor(me)),
                ),
                listOf(doc("Safety Audit Report.pdf", 980_000, r["Joseph"], sign = true)),
            ),
            wf(
                "wf-marketing", "WF-2026-0409", "Marketing Budget Reallocation", WorkflowType.APPROVAL, WorkflowStatus.IN_PROGRESS, WorkflowPriority.MEDIUM,
                "Finance", r["Grace"], ago(6.days), now + 3.days,
                "Move 12 percent of the events budget to digital campaigns.",
                listOf(
                    stage(1, "Operations", StageState.COMPLETED, ago(6.days), actor(me, ActorDecision.APPROVED, ago(5.days), "No operational impact.")),
                    stage(2, "Head of Finance", StageState.ACTIVE, ago(5.days), actor(r["Hassan"])),
                ),
                listOf(doc("Reallocation Table.xlsx", 44_000, r["Grace"])),
            ),
            wf(
                LONG_TITLE, "WF-2026-0447",
                "Procurement Policy Exception: Emergency Purchase of Backup Generators for the Riverton and Harbour Warehouses Ahead of the Rainy Season",
                WorkflowType.APPROVAL, WorkflowStatus.IN_PROGRESS, WorkflowPriority.LOW,
                "Procurement", r["Peter"], ago(2.hours), now + 9.days,
                "A request to buy without the usual three quotes because the supplier lead time is short. It has no attachments.",
                listOf(
                    stage(1, "Procurement lead", StageState.ACTIVE, ago(2.hours), actor(r["Zainab"])),
                    stage(2, "Finance", StageState.UPCOMING, null, actor(r["Daniel"])),
                    stage(3, "Operations", StageState.UPCOMING, null, actor(me), actor(r["Tomas"]), rule = CompletionRule.ALL),
                ),
            ),
        )
        return WorkflowSeedResult(list, setOf(CONFLICT_ID))
    }

    fun lakeside(now: Instant, r: Roster, pool: AttachmentPool): WorkflowSeedResult {
        val w = Workflow(
            WorkflowId("wf-lk-grant"), "LKF-2026-014", "Grant Reporting Sign-off", WorkflowType.APPROVAL, WorkflowStatus.IN_PROGRESS, WorkflowPriority.MEDIUM,
            "Programmes", r["Naledi"], now - 2.days, now + 3.days, "Approve the annual grant report before it goes to the funder.",
            listOf(
                stage(1, "Programme review", StageState.COMPLETED, now - 2.days, actor(r["Ian"], ActorDecision.APPROVED, now - 1.days)),
                stage(2, "Adviser approval", StageState.ACTIVE, now - 1.days, actor(r.me)),
            ),
            listOf(WorkflowAttachment(pool.add("Grant Report 2026.pdf", 2_407, r["Naledi"]), false, false)),
            emptyList(), noViewer,
        )
        return WorkflowSeedResult(listOf(w.copy(events = events(w.owner, w.createdAt, w.status, w.stages, now))), emptySet())
    }

    /** History derived from the stage decisions, newest first. */
    fun events(owner: Person, created: Instant, status: WorkflowStatus, stages: List<WorkflowStage>, now: Instant): List<WorkflowEvent> {
        val out = mutableListOf(WorkflowEvent("ev-created", created, owner, WorkflowEventKind.CREATED, "created this workflow"))
        if (status != WorkflowStatus.DRAFT) out += WorkflowEvent("ev-submitted", created + 10.minutes, owner, WorkflowEventKind.SUBMITTED, "submitted it for approval")
        for (s in stages) for ((i, a) in s.actors.withIndex()) {
            val at = a.decidedAt ?: continue
            val kind = when (a.decision) {
                ActorDecision.APPROVED -> WorkflowEventKind.APPROVED
                ActorDecision.REJECTED -> WorkflowEventKind.REJECTED
                ActorDecision.SIGNED -> WorkflowEventKind.SIGNED
                ActorDecision.SENT_BACK -> WorkflowEventKind.SENT_BACK
                ActorDecision.DELEGATED -> WorkflowEventKind.DELEGATED
                ActorDecision.PENDING -> continue
            }
            out += WorkflowEvent("ev-${s.no}-$i", at, a.person, kind, "${kind.name.lowercase().replace('_', ' ')} at stage ${s.no}: ${s.name}" + (a.comment?.let { " - $it" } ?: ""))
        }
        if (status == WorkflowStatus.COMPLETED) out += WorkflowEvent("ev-done", (stages.mapNotNull { st -> st.actors.mapNotNull { it.decidedAt }.maxOrNull() }.maxOrNull() ?: created) + 5.minutes, owner, WorkflowEventKind.COMPLETED, "workflow completed")
        if (status == WorkflowStatus.CANCELLED) out += WorkflowEvent("ev-cancel", created + 5.days, owner, WorkflowEventKind.CANCELLED, "cancelled this workflow")
        if (status == WorkflowStatus.SENT_BACK) out += WorkflowEvent("ev-back", now - 2.days, stages.getOrNull(1)?.actors?.firstOrNull()?.person ?: owner, WorkflowEventKind.SENT_BACK, "sent it back to stage 1: Clause 4 conflicts with the labour code, please revise")
        return out.sortedByDescending { it.at }
    }
}
