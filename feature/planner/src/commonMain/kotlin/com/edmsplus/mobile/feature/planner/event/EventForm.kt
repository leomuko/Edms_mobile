package com.edmsplus.mobile.feature.planner.event

import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.planner.CalendarEvent
import com.edmsplus.mobile.core.domain.planner.EventDraft
import com.edmsplus.mobile.feature.planner.PlannerRules
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus

/**
 * What the user has typed. For all-day events [endAt] is the start of the last day covered, which is what
 * the date picker shows; the draft stores the midnight after it.
 */
data class EventForm(
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val startAt: Instant? = null,
    val endAt: Instant? = null,
    val allDay: Boolean = false,
    /** Not edited here; kept so saving does not drop them. */
    val attendees: List<UserNo> = emptyList(),
)

enum class EndError { Required, BeforeStart }

data class EventFormErrors(
    val titleMissing: Boolean = false,
    val startMissing: Boolean = false,
    val end: EndError? = null,
) {
    val any: Boolean get() = titleMissing || startMissing || end != null
}

object EventFormRules {
    fun validate(form: EventForm): EventFormErrors {
        val start = form.startAt
        val end = form.endAt
        val endError = when {
            end == null -> EndError.Required
            start == null -> null
            // An all-day event may start and end on the same day; a timed one needs some length.
            form.allDay && end < start -> EndError.BeforeStart
            !form.allDay && end <= start -> EndError.BeforeStart
            else -> null
        }
        return EventFormErrors(titleMissing = form.title.isBlank(), startMissing = start == null, end = endError)
    }

    /** A new event runs for an hour from 09:00 on [date]. */
    fun newOn(date: LocalDate, zone: TimeZone): EventForm {
        val start = date.atStartOfDayIn(zone) + 9.hours
        return EventForm(startAt = start, endAt = start + 1.hours)
    }

    fun withAllDay(form: EventForm, allDay: Boolean, zone: TimeZone): EventForm {
        if (allDay == form.allDay) return form
        fun Instant.date() = PlannerRules.firstDay(this, zone)
        return if (allDay) {
            form.copy(
                allDay = true,
                startAt = form.startAt?.date()?.atStartOfDayIn(zone),
                endAt = form.endAt?.date()?.atStartOfDayIn(zone),
            )
        } else {
            val start = form.startAt?.let { it + 9.hours }
            val end = form.endAt?.let { it + 10.hours }
            form.copy(allDay = false, startAt = start, endAt = end)
        }
    }

    fun toDraft(form: EventForm, zone: TimeZone): EventDraft {
        val end = form.endAt?.let {
            if (form.allDay) {
                PlannerRules.firstDay(it, zone).plus(1, DateTimeUnit.DAY).atStartOfDayIn(zone)
            } else {
                it
            }
        }
        return EventDraft(
            title = form.title.trim(),
            description = form.description.trim(),
            location = form.location.trim(),
            startAt = form.startAt,
            endAt = end,
            allDay = form.allDay,
            attendees = form.attendees,
        )
    }

    fun fromEvent(event: CalendarEvent, zone: TimeZone): EventForm = EventForm(
        title = event.title,
        description = event.description,
        location = event.location.orEmpty(),
        startAt = event.startAt,
        endAt = if (event.allDay) {
            PlannerRules.lastDay(event.startAt, event.endAt, zone).atStartOfDayIn(zone)
        } else {
            event.endAt
        },
        allDay = event.allDay,
        attendees = event.attendees.map { it.userNo },
    )
}
