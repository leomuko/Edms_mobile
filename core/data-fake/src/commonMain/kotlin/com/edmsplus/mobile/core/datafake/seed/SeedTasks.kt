package com.edmsplus.mobile.core.datafake.seed

import com.edmsplus.mobile.core.domain.Comment
import com.edmsplus.mobile.core.domain.CommentId
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.NotificationId
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.notifications.Notification
import com.edmsplus.mobile.core.domain.notifications.NotificationKind
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.tasks.LinkedItem
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.domain.tasks.TaskPriority
import com.edmsplus.mobile.core.domain.tasks.TaskStatus
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

internal object SeedTasks {
    const val DUE_IN_FIVE = "task-board-pack"
    const val THREE_WEEKS_OVERDUE = "task-certificates"

    fun northwind(now: Instant, zone: TimeZone, r: Roster): List<Task> {
        val me = r.me
        val startOfToday = now.toLocalDateTime(zone).date.atStartOfDayIn(zone)
        fun today(hour: Int, minute: Int = 0) = startOfToday + hour.hours + minute.minutes
        fun task(
            id: String,
            title: String,
            description: String = "",
            due: Instant?,
            priority: TaskPriority,
            assignees: List<Person> = listOf(me),
            creator: Person = me,
            allDay: Boolean = false,
            done: Boolean = false,
            link: LinkedItem? = null,
            comments: List<Comment> = emptyList(),
            created: Instant = now - 6.days,
            completedAt: Instant? = null,
        ) = Task(
            TaskId(id), title, description, startAt = if (allDay) due else null, dueAt = due, allDay = allDay, priority = priority,
            status = if (done) TaskStatus.DONE else TaskStatus.TODO, assignees = assignees, creator = creator, createdAt = created,
            completedAt = if (done) completedAt ?: (now - 1.days) else null, linkedItem = link, comments = comments,
        )
        return listOf(
            task(DUE_IN_FIVE, "Send board pack to directors", "Final PDF from Finance, with the cover note.", now + 5.minutes, TaskPriority.P1),
            task(THREE_WEEKS_OVERDUE, "Renew domain and TLS certificates", "Coordinate with IT. Certificates expired on the staging host.", now - 21.days, TaskPriority.P1, created = now - 40.days),
            task("task-q1-feedback", "Review Q1 operating plan feedback", "Collect comments from the four department leads.", today(15), TaskPriority.P2, link = LinkedItem(ItemTarget.Memo(MemoId(SeedMemos.FEEDBACK)), "Feedback requested: Q1 operating plan"), comments = listOf(Comment(CommentId("tc-1"), r["Tomas"], "Please include the facilities numbers.", now - 4.hours))),
            task("task-shortlist", "Approve contractor shortlist", due = today(11), priority = TaskPriority.P2, creator = r["Tomas"], link = LinkedItem(ItemTarget.Workflow(WorkflowId(SeedWorkflows.PAYRUN)), "Payment Run Authorisation: Friday Batch")),
            task("task-bluewater", "Reply to Bluewater about the renewal", due = today(17), priority = TaskPriority.P2),
            task("task-transport", "Book site visit transport", due = startOfToday + 1.days + 9.hours, priority = TaskPriority.P3, assignees = listOf(me, r["Elena"])),
            task("task-fy27", "Prepare facilities budget for FY2027", "Use the template in Finance, FY2027 Planning.", startOfToday + 3.days + 12.hours, TaskPriority.P2),
            task("task-leave-forms", "Collect signed leave forms", due = startOfToday + 5.days + 10.hours, priority = TaskPriority.P4),
            task("task-vendor-checklist", "Update vendor onboarding checklist", due = startOfToday + 7.days + 10.hours, priority = TaskPriority.P3, assignees = listOf(r["Zainab"])),
            task("task-incident-log", "Review security incident log", due = startOfToday + 2.days + 14.hours, priority = TaskPriority.P3, assignees = listOf(r["Joseph"])),
            task("task-rota", "Draft holiday cover rota", due = startOfToday - 2.days + 17.hours, priority = TaskPriority.P2),
            task("task-contractor-date", "Confirm warehouse contractor start date", due = startOfToday - 1.days + 12.hours, priority = TaskPriority.P1, link = LinkedItem(ItemTarget.Memo(MemoId(SeedMemos.FEEDBACK_DONE)), "Feedback on the warehouse expansion business case")),
            task("task-batteries", "Order replacement scanner batteries", due = null, priority = TaskPriority.P4),
            task("task-insurance", "Quarterly insurance check", due = startOfToday + 14.days, priority = TaskPriority.P3, allDay = true),
            task("task-claim", "File expense claim for the conference", due = startOfToday - 1.days + 12.hours, priority = TaskPriority.P3, done = true, completedAt = now - 20.hours),
            task("task-lunch", "Schedule end-of-year team lunch", due = startOfToday - 3.days + 12.hours, priority = TaskPriority.P4, done = true, completedAt = now - 3.days),
            task("task-ack-code", "Send supplier code acknowledgement", due = today(9), priority = TaskPriority.P3, done = true, completedAt = now - 2.hours),
            task("task-fire-report", "Sign off fire drill report", due = startOfToday + 1.days, priority = TaskPriority.P3, creator = r["Elena"], allDay = true),
            task("task-handover", "Write handover notes for the warehouse project", "Cover contacts, open orders and the contractor timeline.", due = startOfToday + 9.days + 16.hours, priority = TaskPriority.P3),
        )
    }

    fun lakeside(now: Instant, zone: TimeZone, r: Roster): List<Task> {
        val startOfToday = now.toLocalDateTime(zone).date.atStartOfDayIn(zone)
        fun t(id: String, title: String, due: Instant?, done: Boolean = false) = Task(
            TaskId(id), title, "", null, due, false, TaskPriority.P3, if (done) TaskStatus.DONE else TaskStatus.TODO, listOf(r.me), r.me, now - 3.days,
            if (done) now - 1.days else null, null, emptyList(),
        )
        return listOf(
            t("lk-task-1", "Send donor update", startOfToday + 10.hours),
            t("lk-task-2", "Review grant budget", startOfToday + 4.days + 10.hours),
            t("lk-task-3", "Book venue for volunteer evening", null, done = true),
        )
    }

    fun notifications(now: Instant, r: Roster): List<Notification> {
        var n = 0
        fun note(kind: NotificationKind, title: String, body: String, ago: Duration, target: ItemTarget?, read: Boolean = false) =
            Notification(NotificationId("n-${(++n).toString().padStart(2, '0')}"), kind, title, body, now - ago, read, target)
        fun wf(id: String) = ItemTarget.Workflow(WorkflowId(id))
        fun memo(id: String) = ItemTarget.Memo(MemoId(id))
        return listOf(
            note(NotificationKind.APPROVAL, "Your approval is needed", "Payment Run Authorisation: Friday Batch is waiting for you.", 2.hours, wf(SeedWorkflows.PAYRUN)),
            note(NotificationKind.APPROVAL, "Your signature is needed", "Consultancy Agreement: Brightpath Advisory", 3.hours, wf(SeedWorkflows.ESIGN_ONE)),
            note(NotificationKind.MEMO, "New memo from Hassan Dube", "Year-end close timetable and cut-off dates", 3.hours, memo(SeedMemos.ACK_DUE_SOON)),
            note(NotificationKind.TASK, "Task due soon", "Send board pack to directors is due in a few minutes.", 10.minutes, ItemTarget.Task(TaskId(SeedTasks.DUE_IN_FIVE))),
            note(NotificationKind.MEMO, "Feedback requested", "Tomas Brandt asked for your comments on the Q1 operating plan.", 5.hours, memo(SeedMemos.FEEDBACK)),
            note(NotificationKind.MENTION, "Elena Rossi mentioned you", "I will send facilities numbers separately.", 3.hours, memo(SeedMemos.FEEDBACK), read = true),
            note(NotificationKind.APPROVAL, "Your approval is needed", "Equipment Purchase PO-2217 is waiting for you.", 20.hours, wf(SeedWorkflows.CONFLICT)),
            note(NotificationKind.APPROVAL, "Your signature is needed", "Vendor Onboarding Pack: Harbourline Couriers (2 documents)", 1.days, wf(SeedWorkflows.ESIGN_TWO)),
            note(NotificationKind.MEMO, "Payment cut-off moved to Thursday", "Daniel Mwangi marked this memo urgent.", 26.hours, memo(SeedMemos.ACK_OVERDUE)),
            note(NotificationKind.LETTER, "New letter in your tray", "Notice of rent review: Riverton premises", 1.days, ItemTarget.Letter(com.edmsplus.mobile.core.domain.LetterId(SeedLetters.ACK_LETTER))),
            note(NotificationKind.WORKFLOW_UPDATE, "Workflow moved on", "Travel Request: Nairobi Logistics Conference is now with Finance.", 3.days, wf(SeedWorkflows.TRAVEL), read = true),
            note(NotificationKind.WORKFLOW_UPDATE, "Workflow was sent back", "Priya Nair sent Annual Leave Policy Change back to stage 1.", 2.days, wf(SeedWorkflows.SENT_BACK)),
            note(NotificationKind.CIRCULAR, "New circular", "Reminder: lock your screen and report phishing", 1.days, ItemTarget.Circular(com.edmsplus.mobile.core.domain.CircularId("circ-security"))),
            note(NotificationKind.CIRCULAR, "New circular", "Public holiday arrangements", 3.hours, ItemTarget.Circular(com.edmsplus.mobile.core.domain.CircularId("circ-holiday"))),
            note(NotificationKind.MEETING, "Meeting starts tomorrow", "Warehouse expansion steering group at 10:00.", 6.hours, ItemTarget.Meeting(com.edmsplus.mobile.core.domain.MeetingId("mtg-steering"))),
            note(NotificationKind.TASK, "Task assigned to you", "Sign off fire drill report, from Elena Rossi.", 2.days, ItemTarget.Task(TaskId("task-fire-report")), read = true),
            note(NotificationKind.WORKFLOW_UPDATE, "Workflow completed", "New Hire Equipment Request was approved.", 10.days, wf("wf-newhire"), read = true),
            note(NotificationKind.WORKFLOW_UPDATE, "Workflow rejected", "Software Licence Renewal: Design Suite was rejected by Finance.", 11.days, wf("wf-licence"), read = true),
            note(NotificationKind.SYSTEM, "Welcome to EDMS+", "Take a look around. This is a demo with invented data.", 30.days, null, read = true),
            note(NotificationKind.MEMO, "New memo from Joseph Bett", "Network maintenance on Saturday night", 6.hours, memo("memo-network")),
            note(NotificationKind.MEMO, "Reminder: acknowledge", "Supplier code of conduct reminder is due in 5 days.", 1.days, memo("memo-conduct"), read = true),
            note(NotificationKind.TASK, "Task overdue", "Confirm warehouse contractor start date was due yesterday.", 12.hours, ItemTarget.Task(TaskId("task-contractor-date"))),
            note(NotificationKind.SYSTEM, "Storage almost full", "The Finance folder is using 92 percent of its space.", 4.days, ItemTarget.Folder(com.edmsplus.mobile.core.domain.FolderId("fld-finance"))),
            note(NotificationKind.APPROVAL, "Approval needed, overdue", "Supplier Contract Renewal: Bluewater Facilities", 8.days, wf(SeedWorkflows.OVERDUE)),
            note(NotificationKind.MENTION, "Zainab Kimani mentioned you", "Can Amara confirm the delivery date?", 5.days, ItemTarget.Conversation(com.edmsplus.mobile.core.domain.ConversationId("conv-proc-ops")), read = true),
        )
    }

    fun lakesideNotifications(now: Instant): List<Notification> = listOf(
        Notification(NotificationId("lk-n-1"), NotificationKind.APPROVAL, "Your approval is needed", "Grant Reporting Sign-off", now - 1.days, false, ItemTarget.Workflow(WorkflowId("wf-lk-grant"))),
        Notification(NotificationId("lk-n-2"), NotificationKind.SYSTEM, "Welcome to Lakeside Foundation", "Your workspace is ready.", now - 20.days, true, null),
    )
}
