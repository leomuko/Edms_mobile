package com.edmsplus.mobile.feature.home.common

import androidx.compose.runtime.Composable
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_overdue_days
import com.edmsplus.mobile.feature.home.resources.home_overdue_hours
import com.edmsplus.mobile.feature.home.resources.home_overdue_minutes
import com.edmsplus.mobile.feature.home.resources.home_overdue_now
import com.edmsplus.mobile.feature.home.resources.home_overdue_yesterday
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** How late something is: minutes and hours on the day itself, then calendar days. */
internal sealed interface Lateness {
    data object JustDue : Lateness
    data class Minutes(val count: Int) : Lateness
    data class Hours(val count: Int) : Lateness
    data object Yesterday : Lateness
    data class Days(val count: Int) : Lateness
}

internal fun latenessOf(due: Instant, now: Instant, zone: TimeZone): Lateness {
    val days = due.toLocalDateTime(zone).date.daysUntil(now.toLocalDateTime(zone).date)
    val age = now - due
    return when {
        days >= 2 -> Lateness.Days(days)
        days == 1 -> Lateness.Yesterday
        age < 1.minutes -> Lateness.JustDue
        age < 1.hours -> Lateness.Minutes(age.inWholeMinutes.toInt())
        else -> Lateness.Hours(age.inWholeHours.toInt())
    }
}

@Composable
internal fun Lateness.text(): String = when (this) {
    Lateness.JustDue -> stringResource(Res.string.home_overdue_now)
    is Lateness.Minutes -> stringResource(Res.string.home_overdue_minutes, count)
    is Lateness.Hours -> stringResource(Res.string.home_overdue_hours, count)
    Lateness.Yesterday -> stringResource(Res.string.home_overdue_yesterday)
    is Lateness.Days -> pluralStringResource(Res.plurals.home_overdue_days, count, count)
}
