package com.edmsplus.mobile.feature.planner

import com.edmsplus.mobile.core.domain.planner.CalendarEntryType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

class PlannerRulesTest {
    private val utc = TimeZone.UTC
    private fun june(day: Int) = LocalDate(2026, 6, day)

    @Test
    fun allDayEventEndingAtMidnightCoversOnlyItsDay() {
        val entry = eventEntry("a", "2026-06-10T00:00:00Z", "2026-06-11T00:00:00Z", allDay = true)
        assertEquals(listOf(june(10)), PlannerRules.daysCovered(entry, utc))
    }

    @Test
    fun multiDayEventShowsOnEveryDayItCovers() {
        val entry = eventEntry("a", "2026-06-10T14:00:00Z", "2026-06-12T09:00:00Z")
        assertEquals(listOf(june(10), june(11), june(12)), PlannerRules.daysCovered(entry, utc))
        assertEquals(listOf(entry), PlannerRules.entriesOn(listOf(entry), june(11), utc))
        assertTrue(PlannerRules.entriesOn(listOf(entry), june(13), utc).isEmpty())
    }

    @Test
    fun daysFollowTheDeviceTimeZone() {
        val entry = eventEntry("a", "2026-06-10T22:30:00Z", "2026-06-10T23:30:00Z")
        assertEquals(listOf(june(11)), PlannerRules.daysCovered(entry, TimeZone.of("UTC+03:00")))
    }

    @Test
    fun allDayEntriesComeFirstAndMarkersListEachKindOnce() {
        val timed = eventEntry("timed", "2026-06-10T08:00:00Z", "2026-06-10T09:00:00Z")
        val allDay = eventEntry("all", "2026-06-10T00:00:00Z", "2026-06-11T00:00:00Z", allDay = true)
        assertEquals(listOf(allDay, timed), PlannerRules.entriesOn(listOf(timed, allDay), june(10), utc))
        assertEquals(mapOf(june(10) to listOf(CalendarEntryType.EVENT)), PlannerRules.markers(listOf(timed, allDay), utc))
    }

    @Test
    fun fetchRangeReachesBackForEventsThatStartedEarlier() {
        val range = PlannerRules.fetchRange(2026, 6)
        assertEquals(LocalDate(2026, 4, 17), range.start)
        assertEquals(LocalDate(2026, 7, 7), range.endInclusive)
    }
}
