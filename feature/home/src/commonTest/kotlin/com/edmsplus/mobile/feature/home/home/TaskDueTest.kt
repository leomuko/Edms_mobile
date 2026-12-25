package com.edmsplus.mobile.feature.home.home

import com.edmsplus.mobile.feature.home.task
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class TaskDueTest {
    private val now = Instant.parse("2026-12-23T12:00:00Z")

    @Test
    fun taskWithoutDueDateHasNoDue() {
        assertEquals(TaskDue.None, task("a").dueStatus(now, TimeZone.UTC))
    }

    @Test
    fun timedTaskIsOverdueOnceItsTimePassed() {
        val past = task("a", dueAt = Instant.parse("2026-12-23T08:00:00Z")).dueStatus(now, TimeZone.UTC)
        val later = task("b", dueAt = Instant.parse("2026-12-23T17:00:00Z")).dueStatus(now, TimeZone.UTC)
        assertTrue(past.isOverdue)
        assertFalse(later.isOverdue)
    }

    @Test
    fun allDayTaskDueTodayIsNotOverdueUntilTheDayEnds() {
        val today = task("a", dueAt = Instant.parse("2026-12-23T00:00:00Z"), allDay = true).dueStatus(now, TimeZone.UTC)
        val yesterday = task("b", dueAt = Instant.parse("2026-12-22T00:00:00Z"), allDay = true).dueStatus(now, TimeZone.UTC)
        assertFalse(today.isOverdue)
        assertTrue(yesterday.isOverdue)
    }
}
