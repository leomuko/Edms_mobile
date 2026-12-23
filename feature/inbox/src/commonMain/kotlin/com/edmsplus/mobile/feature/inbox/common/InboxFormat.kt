package com.edmsplus.mobile.feature.inbox.common

import androidx.compose.runtime.Composable
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.PriorityLevel
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.communications.MemoPriority
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_acknowledge_by
import com.edmsplus.mobile.feature.inbox.resources.inbox_acknowledge_by_overdue
import com.edmsplus.mobile.feature.inbox.resources.inbox_acknowledge_requested
import com.edmsplus.mobile.feature.inbox.resources.inbox_reply_by
import com.edmsplus.mobile.feature.inbox.resources.inbox_reply_by_overdue
import com.edmsplus.mobile.feature.inbox.resources.inbox_reply_needed
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource

internal fun MemoPriority.toLevel(): PriorityLevel = when (this) {
    MemoPriority.LOW -> PriorityLevel.Low
    MemoPriority.NORMAL -> PriorityLevel.Normal
    MemoPriority.HIGH -> PriorityLevel.High
    MemoPriority.URGENT -> PriorityLevel.Urgent
}

/** Lists only flag the priorities that need attention. */
internal val MemoPriority.isFlagged: Boolean get() = this == MemoPriority.HIGH || this == MemoPriority.URGENT

/** "14:00" when [due] falls on today's date, otherwise the relative date ("Tomorrow", "12 Dec"). */
internal fun shortDue(due: Instant, now: Instant, zone: TimeZone = TimeZoneContext.System.currentTimeZone()): String =
    if (due.toLocalDateTime(zone).date == now.toLocalDateTime(zone).date) {
        DateText.time(due, zone)
    } else {
        RelativeDateFormatter(clock = FixedClock(now), timeZone = { zone }).format(due)
    }

private class FixedClock(private val instant: Instant) : Clock {
    override fun now(): Instant = instant
}

/** What the user still has to do on a memo, and how urgent that is. */
internal data class NeededAction(val text: String, val tone: Tone)

@Composable
internal fun Memo.neededAction(now: Instant): NeededAction? {
    if (!needsAction) return null
    val due = responseDueAt
    val overdue = due != null && due < now
    return when (requiredResponse) {
        RequiredResponse.ACKNOWLEDGE -> when {
            due == null -> NeededAction(stringResource(Res.string.inbox_acknowledge_requested), Tone.Warning)
            overdue -> NeededAction(stringResource(Res.string.inbox_acknowledge_by_overdue, shortDue(due, now)), Tone.Danger)
            else -> NeededAction(stringResource(Res.string.inbox_acknowledge_by, shortDue(due, now)), Tone.Warning)
        }
        RequiredResponse.FEEDBACK -> when {
            due == null -> NeededAction(stringResource(Res.string.inbox_reply_needed), Tone.Warning)
            overdue -> NeededAction(stringResource(Res.string.inbox_reply_by_overdue, shortDue(due, now)), Tone.Danger)
            else -> NeededAction(stringResource(Res.string.inbox_reply_by, shortDue(due, now)), Tone.Warning)
        }
        RequiredResponse.READ -> null
    }
}
