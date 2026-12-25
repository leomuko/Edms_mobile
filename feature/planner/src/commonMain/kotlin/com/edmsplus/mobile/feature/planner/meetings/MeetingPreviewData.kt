package com.edmsplus.mobile.feature.planner.meetings

import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.MeetingActionId
import com.edmsplus.mobile.core.domain.MeetingId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.parseBody
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.planner.AgendaItem
import com.edmsplus.mobile.core.domain.planner.Attendance
import com.edmsplus.mobile.core.domain.planner.Meeting
import com.edmsplus.mobile.core.domain.planner.MeetingAction
import com.edmsplus.mobile.core.domain.planner.Minutes
import com.edmsplus.mobile.core.domain.planner.MinutesStatus
import com.edmsplus.mobile.core.domain.planner.Participant
import kotlin.time.Instant

internal val previewPerson = Person(
    UserNo(1), "Amara Okello", "amara.okello@example.com", "Operations Manager", "Operations", DepartmentId(1), 1,
)

internal fun previewMeeting() = Meeting(
    id = MeetingId("m"),
    title = "Steering committee",
    startAt = Instant.parse("2026-06-10T09:00:00Z"),
    endAt = Instant.parse("2026-06-10T10:00:00Z"),
    location = "Boardroom",
    chair = previewPerson,
    secretary = previewPerson,
    agenda = listOf(AgendaItem("Budget review", previewPerson, 20)),
    participants = listOf(Participant(previewPerson, Attendance.GOING)),
    myAttendance = Attendance.GOING,
    minutes = Minutes(MinutesStatus.PUBLISHED, parseBody("Budget agreed."), null, null, true),
    actions = listOf(MeetingAction(MeetingActionId("a"), "Send the revised budget", previewPerson, null, false)),
)
