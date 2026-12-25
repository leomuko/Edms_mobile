package com.edmsplus.mobile.core.datafake.seed

import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.EventId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.MeetingActionId
import com.edmsplus.mobile.core.domain.MeetingId
import com.edmsplus.mobile.core.domain.MessageId
import com.edmsplus.mobile.core.domain.TeamId
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.messages.Conversation
import com.edmsplus.mobile.core.domain.messages.ConversationKind
import com.edmsplus.mobile.core.domain.messages.Message
import com.edmsplus.mobile.core.domain.messages.MessageQuote
import com.edmsplus.mobile.core.domain.messages.MessageStatus
import com.edmsplus.mobile.core.domain.messages.Reaction
import com.edmsplus.mobile.core.domain.parseBody
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.planner.AgendaItem
import com.edmsplus.mobile.core.domain.planner.Attendance
import com.edmsplus.mobile.core.domain.planner.CalendarEvent
import com.edmsplus.mobile.core.domain.planner.Meeting
import com.edmsplus.mobile.core.domain.planner.MeetingAction
import com.edmsplus.mobile.core.domain.planner.Minutes
import com.edmsplus.mobile.core.domain.planner.MinutesStatus
import com.edmsplus.mobile.core.domain.planner.Participant
import com.edmsplus.mobile.core.domain.tools.Team
import com.edmsplus.mobile.core.domain.tools.TeamMember
import com.edmsplus.mobile.core.domain.tools.TeamRole
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

internal class ChatSeed(val conversations: List<Conversation>, val messages: List<Message>)

internal object SeedCollab {
    private class Line(val who: String, val text: String, val minutesAgo: Long, val unread: Boolean = false, val extra: (Message) -> Message = { it })

    fun chats(now: Instant, r: Roster): ChatSeed {
        val me = r.me
        val conversations = mutableListOf<Conversation>()
        val messages = mutableListOf<Message>()

        fun chat(id: String, title: String?, kind: ConversationKind, members: List<Person>, muted: Boolean = false, lines: List<Line>) {
            val cid = ConversationId(id)
            val built = lines.mapIndexed { i, l ->
                val sender = if (l.who == "me") me else r[l.who]
                val fromMe = sender.userNo == me.userNo
                val msg = Message(
                    MessageId("$id-m${i + 1}"), cid, sender, fromMe, l.text, now - l.minutesAgo.minutes, null, false,
                    if (fromMe) (if (l.unread) MessageStatus.SENT else MessageStatus.READ) else MessageStatus.READ, null, emptyList(), emptyList(),
                )
                l.extra(msg)
            }
            messages += built
            val unread = lines.count { it.unread && it.who != "me" }
            conversations += Conversation(
                cid, kind, title ?: members.first { it.userNo != me.userNo }.name, members, built.last().text, built.last().sentAt, unread, muted,
            )
        }
        fun react(emoji: String, vararg who: Person) = { m: Message -> m.copy(reactions = listOf(Reaction(emoji, who.map { it.userNo }, who.any { it.userNo == me.userNo }))) }

        chat(
            "conv-daniel", null, ConversationKind.DIRECT, listOf(me, r["Daniel"]),
            lines = listOf(
                Line("Daniel", "Morning. Did you see the cut-off memo?", 300), Line("me", "Yes, I will brief the team today.", 290),
                Line("Daniel", "Great. Can you sign off the payment run before noon?", 40, unread = true), Line("Daniel", "It is due in a few minutes after that.", 38, unread = true),
            ),
        )
        chat(
            "conv-zainab", null, ConversationKind.DIRECT, listOf(me, r["Zainab"]),
            lines = listOf(
                Line("Zainab", "Bluewater replied with their fee schedule.", 1500), Line("me", "Thanks. Is it the same as last year?", 1490),
                Line("Zainab", "Slightly lower. I attached the walk-round notes too.", 1480) { it.copy(attachments = listOf(Attachment(FileId(SeedDocuments.NOTES_FILE), "Facilities Walk-round Notes.txt", FileKind.TEXT, 780))) },
                Line("me", "Perfect, let's renew.", 1470, extra = react("\uD83D\uDC4D", r["Zainab"])),
            ),
        )
        chat(
            "conv-joseph", null, ConversationKind.DIRECT, listOf(me, r["Joseph"]), muted = true,
            lines = listOf(Line("Joseph", "Maintenance window is Saturday 22:00.", 800), Line("me", "Noted.", 790), Line("me", "Please warn the warehouse team too.", 700, unread = true)),
        )
        chat(
            "conv-tomas", null, ConversationKind.DIRECT, listOf(me, r["Tomas"]),
            lines = listOf(
                Line("Tomas", "Do you have the warehouse timeline?", 3000), Line("me", "Draft is in Operations, Projects.", 2990),
                Line("Tomas", "Thanks, reviewing tonight.", 2980),
            ),
        )
        chat(
            "conv-elena", null, ConversationKind.DIRECT, listOf(me, r["Elena"]),
            lines = listOf(
                Line("Elena", "The lift engineer is booked for 6 January.", 5000), Line("me", "Good. Tell reception.", 4990),
                Line("me", "This message is going to fail on purpose", 4980) { it.copy(status = MessageStatus.FAILED) },
            ),
        )
        chat(
            "conv-warehouse", "Warehouse project", ConversationKind.GROUP, listOf(me, r["Tomas"], r["Elena"], r["Zainab"], r["Joseph"]),
            lines = listOf(
                Line("Elena", "Contractor confirmed the 12th as start date.", 2200), Line("Tomas", "Can we get that in writing?", 2190),
                Line("me", "I will ask Priya to add it to the agreement.", 2180, extra = react("\uD83D\uDC4D", r["Tomas"], r["Elena"])),
                Line("Zainab", "Quotes for racking are in. Three suppliers.", 600, unread = true),
                Line("Joseph", "Network cabling quote to follow.", 400, unread = true) { it.copy(replyTo = MessageQuote(MessageId("conv-warehouse-m4"), "Zainab Kimani", "Quotes for racking are in. Three suppliers.")) },
                Line("Elena", "Site visit on Friday, 09:00.", 120, unread = true),
            ),
        )
        chat(
            "conv-ops", "Operations team", ConversationKind.GROUP, listOf(me, r["Tomas"], r["Elena"], r["Joseph"]),
            lines = listOf(
                Line("Tomas", "Reminder: all-hands on 14 January.", 7000), Line("me", "Agenda input is due Friday.", 6900, extra = { it.copy(editedAt = it.sentAt + 5.minutes) }),
                Line("Elena", "Message deleted", 6800) { it.copy(deleted = true, text = "") },
            ),
        )
        chat(
            "conv-proc-ops", "Procurement x Operations", ConversationKind.GROUP, listOf(me, r["Zainab"], r["Peter"], r["Elena"]),
            lines = listOf(
                Line("Peter", "Tender evaluation matrix is ready for review.", 4300), Line("Zainab", "Can Amara confirm the delivery date?", 4200, unread = true),
            ),
        )
        return ChatSeed(conversations.sortedByDescending { it.lastActivityAt }, messages)
    }

    fun events(now: Instant, zone: TimeZone, r: Roster): List<CalendarEvent> {
        val day0 = now.toLocalDateTime(zone).date.atStartOfDayIn(zone)
        fun e(id: String, title: String, dayOffset: Int, hour: Int, hours: Int, location: String?, by: Person = r.me, allDay: Boolean = false, attendees: List<Person> = emptyList()) =
            CalendarEvent(EventId(id), title, "", location, day0 + dayOffset.days + hour.hours, day0 + dayOffset.days + hour.hours + (if (allDay) 24 else hours).hours, allDay, attendees, by)
        return listOf(
            e("ev-standup", "Operations stand-up", 0, 8, 1, "Operations room", attendees = listOf(r["Tomas"], r["Elena"])),
            e("ev-vendor-call", "Call with Bluewater", 0, 14, 1, "Video call", attendees = listOf(r["Zainab"])),
            e("ev-lunch", "Team lunch", 1, 12, 2, "Riverton Cafe", r["Elena"], attendees = listOf(r.me)),
            e("ev-training", "Fire warden training", 2, 9, 3, "Training room", r["Elena"]),
            e("ev-audit-prep", "Audit preparation", 3, 10, 2, "Finance office", r["Hassan"], attendees = listOf(r.me)),
            e("ev-holiday", "Office closed", 5, 0, 24, null, r["Samuel"], allDay = true),
            e("ev-board", "Board dinner", 6, 18, 3, "Harbour Hotel", r["Tomas"]),
            e("ev-1on1", "One-to-one with Tomas", 7, 11, 1, "Tomas's office", r["Tomas"], attendees = listOf(r.me)),
            e("ev-inventory", "Year-end stock count", 8, 8, 8, "Warehouse"),
            e("ev-review", "Annual performance review", 12, 15, 1, "HR office", r["Samuel"]),
            e("ev-past-offsite", "Planning offsite", -3, 9, 7, "Lakeview Lodge", r["Tomas"]),
            e("ev-birthday", "Cake for Peter's first month", -1, 15, 1, "Kitchen", r["Peter"]),
        )
    }

    fun meetings(now: Instant, zone: TimeZone, r: Roster): List<Meeting> {
        val me = r.me
        val day0 = now.toLocalDateTime(zone).date.atStartOfDayIn(zone)
        fun parts(vararg p: Pair<Person, Attendance?>) = p.map { Participant(it.first, it.second) }
        fun act(id: String, text: String, owner: Person, due: Int, done: Boolean) = MeetingAction(MeetingActionId(id), text, owner, day0 + due.days + 17.hours, done)
        fun minutes(status: MinutesStatus, text: String, published: Instant? = null, acked: Instant? = null, requires: Boolean = true) =
            Minutes(status, parseBody(text), published, acked, requires && status == MinutesStatus.PUBLISHED)
        val none = Minutes(MinutesStatus.NONE, emptyList(), null, null, false)
        val agenda = { items: List<Triple<String, Person?, Int?>> -> items.map { AgendaItem(it.first, it.second, it.third) } }
        return listOf(
            Meeting(
                MeetingId("mtg-steering"), "Warehouse expansion steering group", day0 + 1.days + 10.hours, day0 + 1.days + 11.hours + 30.minutes, "Boardroom", r["Tomas"], r["Elena"],
                agenda(listOf(Triple("Progress against timeline", r["Elena"], 15), Triple("Budget position", r["Hassan"], 20), Triple("Contractor risks", me, 20), Triple("Decisions and next steps", null, 10))),
                parts(me to null, r["Tomas"] to Attendance.GOING, r["Elena"] to Attendance.GOING, r["Hassan"] to Attendance.MAYBE, r["Zainab"] to null, r["Joseph"] to Attendance.NOT_GOING),
                null, none, emptyList(),
            ),
            Meeting(
                MeetingId("mtg-vendor"), "Vendor performance review", day0 + 3.days + 14.hours, day0 + 3.days + 15.hours, "Meeting room 2", r["Zainab"], r["Peter"],
                agenda(listOf(Triple("Service levels", r["Zainab"], 20), Triple("Open incidents", null, 20))),
                parts(me to Attendance.GOING, r["Zainab"] to Attendance.GOING, r["Peter"] to Attendance.GOING, r["Joseph"] to null),
                Attendance.GOING, none, emptyList(),
            ),
            Meeting(
                MeetingId("mtg-safety"), "Safety committee", day0 + 8.days + 9.hours, day0 + 8.days + 10.hours, "Training room", r["Elena"], r["Samuel"],
                agenda(listOf(Triple("Fire drill report", r["Elena"], 15), Triple("Incident review", r["Joseph"], 15))),
                parts(me to null, r["Elena"] to Attendance.GOING, r["Samuel"] to Attendance.GOING),
                null, none, emptyList(),
            ),
            Meeting(
                MeetingId("mtg-ops-weekly"), "Operations weekly", day0 - 2.days + 9.hours, day0 - 2.days + 10.hours, "Operations room", r["Tomas"], me,
                agenda(listOf(Triple("Last week's actions", me, 10), Triple("Facilities update", r["Elena"], 15), Triple("Any other business", null, 10))),
                parts(me to Attendance.GOING, r["Tomas"] to Attendance.GOING, r["Elena"] to Attendance.GOING, r["Joseph"] to Attendance.NOT_GOING),
                Attendance.GOING,
                minutes(MinutesStatus.PUBLISHED, "The group reviewed last week's actions and agreed to close three.\n\n- Lift panel repair booked for 6 January\n- North gate lighting escalated to the landlord\n- Holiday rota to be circulated by Friday", published = now - 1.days),
                listOf(act("act-1", "Circulate the holiday cover rota", me, 3, false), act("act-2", "Escalate gate lighting to the landlord", r["Elena"], 2, false), act("act-3", "Close three completed actions", r["Tomas"], -1, true)),
            ),
            Meeting(
                MeetingId("mtg-tender"), "Cleaning tender evaluation", day0 - 9.days + 13.hours, day0 - 9.days + 15.hours, "Meeting room 1", r["Zainab"], r["Peter"],
                agenda(listOf(Triple("Scoring results", r["Peter"], 45), Triple("Recommendation", r["Zainab"], 30))),
                parts(me to Attendance.GOING, r["Zainab"] to Attendance.GOING, r["Peter"] to Attendance.GOING),
                Attendance.GOING, minutes(MinutesStatus.IN_REVIEW, "Scores were agreed. The recommendation is awaiting review by the chair."), listOf(act("act-4", "Send award letter to the winning bidder", r["Zainab"], 4, false)),
            ),
            Meeting(
                MeetingId("mtg-budget"), "FY2027 budget review", day0 - 16.days + 10.hours, day0 - 16.days + 12.hours, "Boardroom", r["Hassan"], r["Grace"],
                agenda(listOf(Triple("Assumptions", r["Hassan"], 30), Triple("Department requests", null, 60))),
                parts(me to Attendance.MAYBE, r["Hassan"] to Attendance.GOING, r["Grace"] to Attendance.GOING, r["Tomas"] to Attendance.GOING),
                Attendance.MAYBE, minutes(MinutesStatus.APPROVED, "Assumptions were approved with a 4 percent inflation allowance.\n\n- Department requests due by 15 January"), emptyList(),
            ),
        )
    }

    fun teams(now: Instant, r: Roster, files: List<FileItem>): List<Team> {
        fun shared(vararg names: String) = names.mapNotNull { n -> files.firstOrNull { it.name == n } }
        fun members(owner: Person, vararg p: Person) = listOf(TeamMember(owner, TeamRole.OWNER)) + p.map { TeamMember(it, TeamRole.MEMBER) }
        return listOf(
            Team(TeamId("team-warehouse"), "Warehouse Expansion", "Everything for the Harbour warehouse project.", members(r.me, r["Tomas"], r["Elena"], r["Zainab"], r["Joseph"], r["Hassan"]),
                shared("Warehouse Expansion Business Case.docx", "Warehouse Site Photo.png", "Contractor Shortlist.xlsx"), ConversationId("conv-warehouse")),
            Team(TeamId("team-procops"), "Procurement and Operations", "Weekly sync on tenders and supplier performance.", members(r["Zainab"], r.me, r["Peter"], r["Elena"]),
                shared("Tender Evaluation Matrix.xlsx"), ConversationId("conv-proc-ops")),
            Team(TeamId("team-yearend"), "Year-end Close", "Finance and budget holders working on the close.", members(r["Hassan"], r.me, r["Daniel"], r["Grace"], r["Lena"]),
                shared("FY2026 Operating Budget.xlsx", "Monthly Management Accounts - November.pdf"), null),
            Team(TeamId("team-safety"), "Safety Committee", "Drills, audits and incident reviews.", members(r["Elena"], r["Samuel"], r["Joseph"]), emptyList(), null),
        )
    }
}
