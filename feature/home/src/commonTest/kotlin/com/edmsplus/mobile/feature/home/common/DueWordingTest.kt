package com.edmsplus.mobile.feature.home.common

import com.edmsplus.mobile.core.domain.home.ActionBucket
import com.edmsplus.mobile.feature.home.needsActionItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class DueWordingTest {
    private val now = Instant.parse("2026-12-23T12:00:00Z")

    private fun lateness(due: String) = latenessOf(Instant.parse(due), now, TimeZone.UTC)

    @Test
    fun sameDayIsCountedInMinutesThenHours() {
        assertEquals(Lateness.JustDue, lateness("2026-12-23T11:59:30Z"))
        assertEquals(Lateness.Minutes(5), lateness("2026-12-23T11:55:00Z"))
        assertEquals(Lateness.Hours(3), lateness("2026-12-23T09:00:00Z"))
    }

    @Test
    fun earlierDaysAreCountedByCalendarDay() {
        assertEquals(Lateness.Yesterday, lateness("2026-12-22T23:00:00Z"))
        assertEquals(Lateness.Days(2), lateness("2026-12-21T23:00:00Z"))
        assertEquals(Lateness.Days(21), lateness("2026-12-02T12:00:00Z"))
    }

    @Test
    fun overdueFollowsTheClockNotOnlyTheLoadedGroup() {
        val item = needsActionItem("a").copy(dueAt = now)
        assertFalse(item.isOverdueAt(now))
        assertTrue(item.isOverdueAt(Instant.parse("2026-12-23T12:00:01Z")))
        assertTrue(needsActionItem("b", ActionBucket.OVERDUE).isOverdueAt(now))
    }

    @Test
    fun actionPillMovesBelowTheTextAtLargeFontSizes() {
        assertFalse(stacksActionPill(1.0f))
        assertTrue(stacksActionPill(1.3f))
        assertTrue(stacksActionPill(2.0f))
    }
}
