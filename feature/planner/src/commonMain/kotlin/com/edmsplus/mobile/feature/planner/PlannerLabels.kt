package com.edmsplus.mobile.feature.planner

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.planner.Attendance
import com.edmsplus.mobile.core.domain.planner.CalendarEntryType
import com.edmsplus.mobile.core.domain.planner.MinutesStatus
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.feature.planner.resources.*
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import org.jetbrains.compose.resources.stringResource

val CalendarEntryType.tone: Tone
    get() = when (this) {
        CalendarEntryType.EVENT -> Tone.Info
        CalendarEntryType.TASK -> Tone.Warning
        CalendarEntryType.MEETING -> Tone.Success
    }

val CalendarEntryType.icon: ImageVector
    get() = when (this) {
        CalendarEntryType.EVENT -> EdmsIcons.Calendar
        CalendarEntryType.TASK -> EdmsIcons.SquareCheck
        CalendarEntryType.MEETING -> EdmsIcons.Users
    }

@Composable
fun CalendarEntryType.kindLabel(): String = stringResource(
    when (this) {
        CalendarEntryType.EVENT -> Res.string.planner_kind_event
        CalendarEntryType.TASK -> Res.string.planner_kind_task
        CalendarEntryType.MEETING -> Res.string.planner_kind_meeting
    },
)

@Composable
fun CalendarEntryType.filterLabel(): String = stringResource(
    when (this) {
        CalendarEntryType.EVENT -> Res.string.planner_type_event
        CalendarEntryType.TASK -> Res.string.planner_type_task
        CalendarEntryType.MEETING -> Res.string.planner_type_meeting
    },
)

@Composable
fun Attendance?.label(): String = stringResource(
    when (this) {
        Attendance.GOING -> Res.string.planner_going
        Attendance.NOT_GOING -> Res.string.planner_not_going
        Attendance.MAYBE -> Res.string.planner_maybe
        null -> Res.string.planner_no_reply
    },
)

val Attendance?.tone: Tone
    get() = when (this) {
        Attendance.GOING -> Tone.Success
        Attendance.NOT_GOING -> Tone.Danger
        Attendance.MAYBE -> Tone.Warning
        null -> Tone.Neutral
    }

@Composable
fun MinutesStatus.label(): String = stringResource(
    when (this) {
        MinutesStatus.NONE -> Res.string.planner_minutes_none
        MinutesStatus.DRAFT -> Res.string.planner_minutes_draft
        MinutesStatus.IN_REVIEW -> Res.string.planner_minutes_review
        MinutesStatus.APPROVED -> Res.string.planner_minutes_approved
        MinutesStatus.PUBLISHED -> Res.string.planner_minutes_published
    },
)

val MinutesStatus.tone: Tone
    get() = when (this) {
        MinutesStatus.NONE, MinutesStatus.DRAFT -> Tone.Neutral
        MinutesStatus.IN_REVIEW -> Tone.Warning
        MinutesStatus.APPROVED -> Tone.Info
        MinutesStatus.PUBLISHED -> Tone.Success
    }

/** "12 Dec 2026, 09:00 to 10:00", spanning days where needed. */
@Composable
fun whenText(start: Instant, end: Instant, allDay: Boolean, zone: TimeZone = TimeZoneContext.System.currentTimeZone()): String {
    val first = PlannerRules.firstDay(start, zone)
    val last = PlannerRules.lastDay(start, end, zone)
    return if (allDay) {
        val days = if (first == last) {
            DateText.date(first)
        } else {
            stringResource(Res.string.planner_time_range, DateText.date(first), DateText.date(last))
        }
        "$days, ${stringResource(Res.string.planner_all_day)}"
    } else if (first == PlannerRules.firstDay(end, zone)) {
        "${DateText.date(first)}, " +
            stringResource(Res.string.planner_time_range, DateText.time(start, zone), DateText.time(end, zone))
    } else {
        stringResource(Res.string.planner_time_range, DateText.dateTime(start, zone), DateText.dateTime(end, zone))
    }
}
