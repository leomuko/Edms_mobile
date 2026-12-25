package com.edmsplus.mobile.core.datafake.seed

import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.Comment
import com.edmsplus.mobile.core.domain.CommentId
import com.edmsplus.mobile.core.domain.DraftId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.communications.MemoDraft
import com.edmsplus.mobile.core.domain.communications.MemoPriority
import com.edmsplus.mobile.core.domain.communications.MemoResponse
import com.edmsplus.mobile.core.domain.communications.RecipientStatus
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.parseBody
import com.edmsplus.mobile.core.domain.people.Person
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal class MemoSeedResult(val memos: List<Memo>, val drafts: List<MemoDraft>)

internal object SeedMemos {
    const val ACK_DUE_SOON = "memo-year-end"
    const val ACK_OVERDUE = "memo-cutoff"
    const val ACK_POLICY = "memo-policy"
    const val FEEDBACK = "memo-q1-plan"
    const val FEEDBACK_DONE = "memo-warehouse-case"
    const val READ_ONLY = "memo-closure"
    const val SENT_PARTIAL = "memo-site-visit"
    const val SIX_ATTACHMENTS = FEEDBACK
    const val NO_ATTACHMENTS = READ_ONLY
    const val DRAFT_HOLIDAY = "draft-holiday-rota"

    private var refCounter = 40

    fun northwind(now: Instant, r: Roster, pool: AttachmentPool): MemoSeedResult {
        val me = r.me
        refCounter = 40

        fun pdf(ref: String) = pool.add("$ref.pdf".replace('/', '-'), 96_000, me).fileId

        @Suppress("LongParameterList")
        fun memo(
            id: String,
            subject: String,
            text: String,
            sender: Person,
            to: List<Person> = listOf(me),
            ago: Duration,
            priority: MemoPriority = MemoPriority.NORMAL,
            response: RequiredResponse = RequiredResponse.READ,
            dueIn: Duration? = null,
            read: Boolean = true,
            acknowledged: Boolean = false,
            reply: String? = null,
            attachments: List<Attachment> = emptyList(),
            cc: List<Person> = emptyList(),
            comments: List<Comment> = emptyList(),
            readBy: Int? = null,
        ): Memo {
            val sent = now - ago
            val sentByMe = sender.userNo == me.userNo
            val ref = "MEM/${sender.department.take(3).uppercase()}/2026/${++refCounter}"
            val body = parseBody(text)
            return Memo(
                id = MemoId(id), reference = ref, subject = subject, body = body,
                preview = text.substringBefore('\n').take(120),
                sender = sender, to = to, cc = cc, thru = emptyList(), sentAt = sent, priority = priority,
                requiredResponse = response, responseDueAt = dueIn?.let { now + it },
                sentByMe = sentByMe,
                readAt = if (!sentByMe && read) sent + 40.minutes else null,
                acknowledgedAt = if (acknowledged) sent + 2.hours else null,
                response = reply?.let { MemoResponse(it, sent + 3.hours) },
                attachments = attachments, comments = comments,
                recipients = if (sentByMe) to.mapIndexed { i, p ->
                    val didRead = i < (readBy ?: to.size)
                    RecipientStatus(
                        p, if (didRead) sent + 25.minutes * (i + 1) else null,
                        if (didRead && response == RequiredResponse.ACKNOWLEDGE && i % 2 == 0) sent + 30.minutes * (i + 2) else null,
                        if (didRead && response == RequiredResponse.FEEDBACK && i % 2 == 0) sent + 40.minutes * (i + 2) else null,
                    )
                } else emptyList(),
                pdfFileId = pdf(ref),
            )
        }

        fun att(name: String, bytes: Long, by: Person) = pool.add(name, bytes, by)
        fun existing(id: String, name: String, bytes: Long) = Attachment(FileId(id), name, FileKind.fromFileName(name), bytes)
        val finance = r.inDepartment("Finance") - me
        val ops = r.inDepartment("Operations") + r.inDepartment("Procurement")
        val twelve = (ops + r["Joseph"] + r["Mariam"] + r["Grace"] + r["Priya"] + r["Samuel"]).distinct().filter { it.userNo != me.userNo }.take(12)

        val memos = listOf(
            memo(
                ACK_DUE_SOON, "Year-end close timetable and cut-off dates",
                "Please note the revised timetable for the year-end close. All accruals and supporting schedules are due to Finance by Friday.\n\n- Purchase orders raised after 18 December roll into the new year\n- Expense claims must be submitted by 22 December\n- Department budget holders confirm accruals by Friday\n\nAcknowledge this memo once you have briefed your team.",
                r["Hassan"], listOf(me) + finance.take(3), 3.hours, MemoPriority.HIGH, RequiredResponse.ACKNOWLEDGE, dueIn = 3.hours, read = false,
                attachments = listOf(att("Year-end Close Timetable.xlsx", 58_000, r["Hassan"]), att("Accrual Template.xlsx", 31_000, r["Hassan"])), cc = listOf(r["Daniel"]),
            ),
            memo(
                ACK_OVERDUE, "Payment cut-off moved to Thursday",
                "The supplier payment cut-off this month is Thursday at noon, a day earlier than usual, because of the bank holiday.\n\nPlease make sure approvals for payment runs are completed before then.",
                r["Daniel"], listOf(me, r["Zainab"], r["Peter"]), 26.hours, MemoPriority.URGENT, RequiredResponse.ACKNOWLEDGE, dueIn = (-2).hours, read = false,
            ),
            memo(
                ACK_POLICY, "Updated Travel and Expense Policy takes effect in January",
                "Version 3.2 of the Travel and Expense Policy replaces the current version from the first working day of the year.\n\nThe main changes are the new daily allowance bands and the approval limits. Please read the attached policy and acknowledge.",
                r["Hassan"], listOf(me), 2.days, MemoPriority.NORMAL, RequiredResponse.ACKNOWLEDGE, dueIn = 2.days, read = false,
                attachments = listOf(existing(SeedDocuments.POLICY_FILE, "Travel and Expense Policy.pdf", 11_283)),
            ),
            memo(
                FEEDBACK, "Feedback requested: Q1 operating plan",
                "Attached is the draft operating plan for the first quarter, with six supporting documents.\n\nPlease reply with your comments on staffing, the warehouse timeline and the facilities budget by tomorrow evening.",
                r["Tomas"], listOf(me, r["Elena"], r["Zainab"], r["Joseph"]), 5.hours, MemoPriority.HIGH, RequiredResponse.FEEDBACK, dueIn = 1.days, read = false,
                attachments = listOf(
                    att("Q1 Operating Plan.docx", 188_000, r["Tomas"]), att("Staffing Forecast.xlsx", 72_000, r["Tomas"]), att("Warehouse Timeline.pdf", 410_000, r["Tomas"]),
                    att("Facilities Budget.xlsx", 64_000, r["Tomas"]), att("Risk Register.xlsx", 49_000, r["Tomas"]), att("Plan Summary.pptx", 2_300_000, r["Tomas"]),
                ),
                comments = listOf(Comment(CommentId("c-q1-1"), r["Elena"], "I will send facilities numbers separately.", now - 3.hours)),
            ),
            memo(
                READ_ONLY, "Office closure over the holidays",
                "The Riverton office will be closed from 24 December to 1 January. The security desk and IT on-call remain available.\n\nWe wish everyone a restful break.",
                r["Samuel"], listOf(me), 2.days, response = RequiredResponse.READ,
            ),
            memo(
                "memo-network", "Network maintenance on Saturday night",
                "IT will upgrade the core switches between 22:00 on Saturday and 04:00 on Sunday. Expect short interruptions to VPN and Wi-Fi.",
                r["Joseph"], listOf(me), 6.hours, read = false, attachments = listOf(att("Maintenance Plan.pdf", 120_000, r["Joseph"])),
            ),
            memo(
                FEEDBACK_DONE, "Feedback on the warehouse expansion business case",
                "Please review the business case for the warehouse expansion and share concerns on cost and delivery risk.",
                r["Tomas"], listOf(me, r["Elena"]), 6.days, MemoPriority.HIGH, RequiredResponse.FEEDBACK, dueIn = (-3).days, reply = "Costs look right. The main risk is the contractor start date; I suggest a firm date in the agreement.",
            ),
            memo(
                "memo-newhire", "New colleague: Peter Njoroge joins Procurement",
                "Please welcome Peter Njoroge, who joins the Procurement team as Procurement Officer. He will work with Zainab on tenders and vendor onboarding.",
                r["Samuel"], listOf(me), 9.days,
            ),
            memo(
                "memo-firedrill", "Fire drill on Wednesday at 10:30",
                "A fire drill will take place on Wednesday at 10:30. Floor wardens please check your lists and acknowledge.",
                r["Elena"], listOf(me), 5.days, response = RequiredResponse.ACKNOWLEDGE, dueIn = (-1).days, acknowledged = true,
            ),
            memo(
                "memo-conduct", "Supplier code of conduct reminder",
                "Everyone who works with suppliers must follow the code of conduct. Please confirm that you have read the latest version.",
                r["Zainab"], listOf(me, r["Peter"]), 3.days, response = RequiredResponse.ACKNOWLEDGE, dueIn = 5.days, attachments = listOf(existing(SeedDocuments.SUPPLIER_CODE_FILE, "Supplier Code of Conduct.pdf", 11_283)),
            ),
            memo(
                "memo-allhands", "Quarterly all-hands: send your agenda input",
                "The next all-hands is on 14 January. Please send one or two topics your team would like covered.",
                r["Tomas"], listOf(me), 4.days, response = RequiredResponse.FEEDBACK, dueIn = 4.days,
            ),
            memo(
                "memo-laptops", "Laptop refresh schedule",
                "Laptop replacements start in February. The schedule is attached; reply to IT if your date clashes with leave.",
                r["Kofi"], listOf(me), 8.days, attachments = listOf(att("Laptop Refresh Schedule.xlsx", 91_000, r["Kofi"])), read = true,
            ),
            memo(
                SENT_PARTIAL, "Warehouse expansion: site visit on Friday",
                "I would like the project group to visit the warehouse site on Friday at 09:00.\n\n- Meet at the main gate\n- Safety boots required\n- Transport leaves the office at 08:30",
                me, twelve, 20.hours, MemoPriority.NORMAL, RequiredResponse.ACKNOWLEDGE, dueIn = 18.hours, readBy = 8,
                attachments = listOf(att("Site Visit Plan.pdf", 150_000, me)),
            ),
            memo(
                "memo-timesheets", "Reminder: submit timesheets by Monday",
                "Please submit your timesheets by Monday 09:00 so payroll can run on time.",
                me, ops.filter { it.userNo != me.userNo }.take(6), 3.days,
            ),
            memo(
                "memo-walkround", "Facilities walk-round notes",
                "Notes from the walk-round are attached. The lift panel and the north gate light need attention before the end of the month.",
                me, listOf(r["Tomas"], r["Elena"]), 7.days, attachments = listOf(Attachment(FileId(SeedDocuments.NOTES_FILE), "Facilities Walk-round Notes.txt", FileKind.TEXT, 780)),
            ),
            memo(
                "memo-sla", "Request for feedback: quarterly service levels",
                "Please give your view on supplier service levels this quarter and any incidents I should know about.",
                me, listOf(r["Zainab"], r["Joseph"], r["Elena"], r["Peter"], r["Kofi"]), 28.hours, response = RequiredResponse.FEEDBACK, dueIn = 2.days, readBy = 3,
            ),
        )
        val drafts = listOf(
            MemoDraft(
                DraftId(DRAFT_HOLIDAY), toPeople = listOf(r["Tomas"].userNo, r["Elena"].userNo), subject = "Holiday cover rota",
                message = "Please find the proposed cover rota for 24 December to 1 January.\n\n- Elena covers the front desk\n- Joseph is on call for IT",
                priority = MemoPriority.NORMAL, updatedAt = now - 5.hours,
            ),
            MemoDraft(DraftId("draft-early"), subject = "Warehouse insurance", message = "", updatedAt = now - 2.days),
        )
        return MemoSeedResult(memos, drafts)
    }

    fun lakeside(now: Instant, r: Roster, pool: AttachmentPool): MemoSeedResult {
        fun m(id: String, subject: String, text: String, from: Person, ago: Duration, response: RequiredResponse, read: Boolean) = Memo(
            MemoId(id), "LKF/MEM/2026/${id.takeLast(1)}", subject, parseBody(text), text.take(100), from, listOf(r.me), emptyList(), emptyList(), now - ago,
            MemoPriority.NORMAL, response, if (response == RequiredResponse.READ) null else now + 2.days, false,
            if (read) now - ago + 1.hours else null, null, null, emptyList(), emptyList(), emptyList(), pool.add("$id.pdf", 90_000, from).fileId,
        )
        return MemoSeedResult(
            listOf(
                m("lk-memo-1", "Board meeting date", "The next board meeting is on 21 January at 10:00.", r["Rosa"], 1.days, RequiredResponse.ACKNOWLEDGE, false),
                m("lk-memo-2", "Office hours over December", "The office is open until 16:00 until the end of the year.", r["Owen"], 4.days, RequiredResponse.READ, true),
            ),
            emptyList(),
        )
    }
}
