package com.edmsplus.mobile.feature.planner

import com.edmsplus.mobile.core.domain.planner.CalendarEntry
import com.edmsplus.mobile.core.domain.planner.CalendarEntryType
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** Days, ordering and query ranges for the calendar. All days are in the device time zone. */
object PlannerRules {
    /** A single entry never covers more than this, so bad data cannot freeze the screen. */
    private const val MAX_DAYS = 366

    /** How far before the month to ask, so events that started earlier and run into it are found. */
    private const val LOOK_BACK_DAYS = 45

    fun firstDay(start: Instant, zone: TimeZone): LocalDate = start.toLocalDateTime(zone).date

    /** The end is exclusive: an event finishing at midnight does not cover the day that starts then. */
    fun lastDay(start: Instant, end: Instant?, zone: TimeZone): LocalDate =
        if (end == null || end <= start) firstDay(start, zone) else firstDay(end - 1.nanoseconds, zone)

    fun daysCovered(entry: CalendarEntry, zone: TimeZone): List<LocalDate> {
        val first = firstDay(entry.startAt, zone)
        val last = lastDay(entry.startAt, entry.endAt, zone)
        return generateSequence(first) { it.plus(1, DateTimeUnit.DAY) }.takeWhile { it <= last }.take(MAX_DAYS).toList()
    }

    /** What happens on [date]: all-day first, then by start time. */
    fun entriesOn(entries: List<CalendarEntry>, date: LocalDate, zone: TimeZone): List<CalendarEntry> =
        entries
            .filter { date >= firstDay(it.startAt, zone) && date <= lastDay(it.startAt, it.endAt, zone) }
            .sortedWith(compareByDescending<CalendarEntry> { it.allDay }.thenBy { it.startAt }.thenBy { it.title })

    /** Which kinds of entry fall on each day, in a fixed order, for the month dots. */
    fun markers(entries: List<CalendarEntry>, zone: TimeZone): Map<LocalDate, List<CalendarEntryType>> =
        entries
            .flatMap { entry -> daysCovered(entry, zone).map { it to entry.type } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, types) -> types.distinct().sorted() }

    /** The days to ask the repository for when showing a month. [month] is 1..12. */
    fun fetchRange(year: Int, month: Int): ClosedRange<LocalDate> {
        val first = LocalDate(year, month, 1)
        val last = first.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
        return first.minus(LOOK_BACK_DAYS, DateTimeUnit.DAY)..last.plus(7, DateTimeUnit.DAY)
    }
}
