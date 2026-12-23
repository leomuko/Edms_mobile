package com.edmsplus.mobile.core.common

import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime

/**
 * Formats a point in time for lists and headers.
 *
 * Past: "Just now", "12 min ago", "2 h ago" (same calendar day), "Yesterday", "3 days ago" (up to 6 days),
 * then "12 Dec", with the year ("12 Dec 2025") when it is not the current year.
 * Future: "In 5 min", "In 2 h" (same calendar day), "Tomorrow", then the absolute date as above.
 *
 * Text is English for now. When localisation arrives this moves behind string resources.
 */
class RelativeDateFormatter(
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZoneContext.System.currentTimeZone() },
) {
    fun format(instant: Instant): String {
        val now = clock.now()
        val zone = timeZone()
        val today = now.toLocalDateTime(zone).date
        val date = instant.toLocalDateTime(zone).date
        val daysAgo = date.daysUntil(today)

        return if (instant <= now) {
            val age = now - instant
            when {
                age < 1.minutes -> "Just now"
                age < 1.hours -> "${age.inWholeMinutes} min ago"
                daysAgo == 0 -> "${age.inWholeHours} h ago"
                daysAgo == 1 -> "Yesterday"
                daysAgo < 7 -> "$daysAgo days ago"
                else -> absolute(date, today)
            }
        } else {
            val untilStart = instant - now
            when {
                daysAgo == 0 && untilStart < 1.hours -> "In ${untilStart.inWholeMinutes.coerceAtLeast(1)} min"
                daysAgo == 0 -> "In ${untilStart.inWholeHours} h"
                daysAgo == -1 -> "Tomorrow"
                else -> absolute(date, today)
            }
        }
    }

    private fun absolute(date: LocalDate, today: LocalDate): String {
        val base = "${date.day} ${MONTHS[date.month.ordinal]}"
        return if (date.year == today.year) base else "$base ${date.year}"
    }

    private companion object {
        val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    }
}
