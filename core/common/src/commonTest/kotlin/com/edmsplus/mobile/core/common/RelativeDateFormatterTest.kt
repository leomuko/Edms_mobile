package com.edmsplus.mobile.core.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext

class RelativeDateFormatterTest {
    // 23 Dec 2026, 15:00 UTC
    private val now = Instant.parse("2026-12-23T15:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }
    private val formatter = RelativeDateFormatter(clock) { TimeZone.UTC }

    private fun ago(duration: Duration) = formatter.format(now - duration)

    private fun fromNow(duration: Duration) = formatter.format(now + duration)

    @Test
    fun underAMinuteIsJustNow() = assertEquals("Just now", ago(30.seconds))

    @Test
    fun underAnHourIsMinutes() = assertEquals("12 min ago", ago(12.minutes))

    @Test
    fun sameDayIsHours() = assertEquals("2 h ago", ago(2.hours))

    @Test
    fun previousCalendarDayIsYesterdayEvenWithinTwentyFourHours() = assertEquals("Yesterday", ago(16.hours))

    @Test
    fun withinAWeekIsDays() {
        assertEquals("2 days ago", ago(2.days))
        assertEquals("6 days ago", ago(6.days))
    }

    @Test
    fun aWeekOrOlderIsDayAndMonthInTheCurrentYear() = assertEquals("16 Dec", ago(7.days))

    @Test
    fun earlierThisYearHasNoYear() = assertEquals("5 Jan", formatter.format(Instant.parse("2026-01-05T09:00:00Z")))

    @Test
    fun otherYearAddsTheYear() = assertEquals("30 Nov 2025", formatter.format(Instant.parse("2025-11-30T09:00:00Z")))

    @Test
    fun timeZoneDecidesTheCalendarDay() {
        val lagos = RelativeDateFormatter(clock) { TimeZoneContext.System.get("Africa/Lagos") } // UTC+1: now is 16:00 on the 23rd
        assertEquals("Yesterday", lagos.format(Instant.parse("2026-12-22T22:30:00Z")))
        assertEquals("1 h ago", lagos.format(Instant.parse("2026-12-23T14:00:00Z")))
    }

    @Test
    fun futureTimesAreRelativeToday() {
        assertEquals("In 5 min", fromNow(5.minutes))
        assertEquals("In 3 h", fromNow(3.hours))
    }

    @Test
    fun nextCalendarDayIsTomorrow() = assertEquals("Tomorrow", fromNow(10.hours))

    @Test
    fun farFutureIsAbsolute() = assertEquals("15 Jan 2027", fromNow(23.days))
}
