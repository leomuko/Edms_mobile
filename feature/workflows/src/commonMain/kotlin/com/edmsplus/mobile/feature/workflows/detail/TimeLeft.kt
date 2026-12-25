package com.edmsplus.mobile.feature.workflows.detail

import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

enum class TimeUnitLeft { Minutes, Hours, Days }

/** How long until a due time, or how long past it, in one unit. [amount] is at least 1. */
data class TimeLeft(val amount: Int, val unit: TimeUnitLeft, val late: Boolean)

/**
 * Time left rounds to the nearest unit (4 days 23 hours reads "in 5 days"); lateness counts only whole units,
 * so it never overstates how late something is.
 */
fun timeLeft(due: Instant, now: Instant): TimeLeft {
    val late = due < now
    val gap = (due - now).absoluteValue
    val (unit, size) = when {
        gap < 1.hours -> TimeUnitLeft.Minutes to 1.minutes
        gap < 1.days -> TimeUnitLeft.Hours to 1.hours
        else -> TimeUnitLeft.Days to 1.days
    }
    val amount = ((if (late) gap else gap + size / 2) / size).toInt()
    return TimeLeft(amount.coerceAtLeast(1), unit, late)
}
