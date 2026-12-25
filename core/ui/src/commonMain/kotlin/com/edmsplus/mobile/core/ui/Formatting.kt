package com.edmsplus.mobile.core.ui

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

private val Months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private const val KB = 1024L
private const val MB = KB * 1024
private const val GB = MB * 1024

/**
 * Exact dates and times for details and forms. Lists use `RelativeDateFormatter`.
 * English for now; both move behind string resources together when the app is localised.
 */
object DateText {
    /** "12 Dec 2026" */
    fun date(date: LocalDate): String = "${date.day} ${Months[date.month.number - 1]} ${date.year}"

    fun date(instant: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): String =
        date(instant.toLocalDateTime(zone).date)

    /** "14:05" */
    fun time(instant: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): String {
        val time = instant.toLocalDateTime(zone).time
        return "${time.hour.twoDigits()}:${time.minute.twoDigits()}"
    }

    /** "12 Dec 2026, 14:05" */
    fun dateTime(instant: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): String =
        "${date(instant, zone)}, ${time(instant, zone)}"

    fun today(clock: Clock = Clock.System, zone: TimeZone = TimeZone.currentSystemDefault()): LocalDate =
        clock.now().toLocalDateTime(zone).date

    private fun Int.twoDigits() = toString().padStart(2, '0')
}

/** "820 B", "12 KB", "3.4 MB". One decimal from megabytes up, dropped when it is zero. */
fun formatFileSize(bytes: Long): String = when {
    bytes < KB -> "$bytes B"
    // 1,048,000 bytes would round to "1024 KB".
    bytes < MB && (bytes + KB / 2) / KB < KB -> "${(bytes + KB / 2) / KB} KB"
    bytes < GB && tenths(bytes, MB) < KB * 10 -> "${oneDecimal(tenths(bytes, MB))} MB"
    else -> "${oneDecimal(tenths(bytes, GB))} GB"
}

private fun tenths(bytes: Long, unit: Long): Long = ((bytes * 10 + unit / 2) / unit).coerceAtLeast(10)

private fun oneDecimal(tenths: Long): String =
    if (tenths % 10 == 0L) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
