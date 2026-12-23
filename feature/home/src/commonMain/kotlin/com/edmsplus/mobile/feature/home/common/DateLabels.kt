package com.edmsplus.mobile.feature.home.common

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

private val WeekdayNames = mapOf(
    DayOfWeek.MONDAY to "Monday",
    DayOfWeek.TUESDAY to "Tuesday",
    DayOfWeek.WEDNESDAY to "Wednesday",
    DayOfWeek.THURSDAY to "Thursday",
    DayOfWeek.FRIDAY to "Friday",
    DayOfWeek.SATURDAY to "Saturday",
    DayOfWeek.SUNDAY to "Sunday",
)
private val MonthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "Wednesday, 23 Dec". English for now, like the other date formatters; moves behind resources with localisation. */
internal fun LocalDate.weekdayAndDay(): String =
    "${WeekdayNames.getValue(dayOfWeek)}, $day ${MonthNames[month.number - 1]}"
