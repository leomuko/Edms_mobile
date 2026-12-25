package com.edmsplus.mobile.feature.tasks

import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.domain.tasks.TaskPriority
import com.edmsplus.mobile.core.domain.tasks.TaskStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

class TaskRulesTest {
    private val zone = TimeZone.UTC
    private val now = Instant.parse("2026-06-10T12:00:00Z")

    @Test
    fun timedTaskIsOverdueOnceItsTimePasses() {
        assertTrue(TaskRules.isOverdue(task("a", dueAt = Instant.parse("2026-06-10T11:59:00Z")), now, zone))
        assertFalse(TaskRules.isOverdue(task("b", dueAt = Instant.parse("2026-06-10T12:01:00Z")), now, zone))
    }

    @Test
    fun allDayTaskIsOverdueOnlyAfterItsDayEnds() {
        val today = task("a", dueAt = Instant.parse("2026-06-10T00:00:00Z"), allDay = true)
        val yesterday = task("b", dueAt = Instant.parse("2026-06-09T00:00:00Z"), allDay = true)
        assertFalse(TaskRules.isOverdue(today, now, zone))
        assertTrue(TaskRules.isOverdue(yesterday, now, zone))
    }

    @Test
    fun doneAndUndatedTasksAreNeverOverdue() {
        assertFalse(TaskRules.isOverdue(task("a", dueAt = Instant.parse("2026-01-01T00:00:00Z"), status = TaskStatus.DONE), now, zone))
        assertFalse(TaskRules.isOverdue(task("b"), now, zone))
    }

    @Test
    fun dateGroupingPutsOverdueFirstThenDaysThenNoDateThenCompleted() {
        val tasks = listOf(
            task("late", dueAt = Instant.parse("2026-06-01T09:00:00Z")),
            task("today", dueAt = Instant.parse("2026-06-10T17:00:00Z")),
            task("later", dueAt = Instant.parse("2026-06-12T09:00:00Z")),
            task("someday"),
            task("done", dueAt = Instant.parse("2026-06-05T09:00:00Z"), status = TaskStatus.DONE),
        )
        val keys = TaskRules.group(tasks, TaskGrouping.DATE, now, zone).map { it.key }
        assertEquals(
            listOf(
                GroupKey.Overdue,
                GroupKey.Day(LocalDate(2026, 6, 10)),
                GroupKey.Day(LocalDate(2026, 6, 12)),
                GroupKey.NoDate,
                GroupKey.Completed,
            ),
            keys,
        )
    }

    @Test
    fun priorityGroupingIsOrderedAndSkipsEmptyGroups() {
        val tasks = listOf(task("a", priority = TaskPriority.P4), task("b", priority = TaskPriority.P1), task("c", priority = TaskPriority.P4))
        val groups = TaskRules.group(tasks, TaskGrouping.PRIORITY, now, zone)
        assertEquals(listOf(GroupKey.Priority(TaskPriority.P1), GroupKey.Priority(TaskPriority.P4)), groups.map { it.key })
        assertEquals(2, groups.last().tasks.size)
    }

    @Test
    fun statusGroupingFollowsTheWorkOrder() {
        val tasks = listOf(task("a", status = TaskStatus.DONE), task("b", status = TaskStatus.IN_PROGRESS), task("c"))
        val keys = TaskRules.group(tasks, TaskGrouping.STATUS, now, zone).map { it.key }
        assertEquals(
            listOf(GroupKey.Status(TaskStatus.TODO), GroupKey.Status(TaskStatus.IN_PROGRESS), GroupKey.Status(TaskStatus.DONE)),
            keys,
        )
    }

    @Test
    fun monthMarkersListDistinctPrioritiesOfOpenTasksMostUrgentFirst() {
        val day = Instant.parse("2026-06-15T09:00:00Z")
        val tasks = listOf(
            task("a", dueAt = day, priority = TaskPriority.P4),
            task("b", dueAt = day, priority = TaskPriority.P1),
            task("c", dueAt = day, priority = TaskPriority.P1),
            task("d", dueAt = day, status = TaskStatus.DONE, priority = TaskPriority.P2),
            task("e"),
        )
        val markers = TaskRules.monthMarkers(tasks, zone)
        assertEquals(mapOf(LocalDate(2026, 6, 15) to listOf(Tone.Danger, Tone.Neutral)), markers)
    }

    @Test
    fun tasksOnADayAreThoseDueThen() {
        val tasks = listOf(task("a", dueAt = Instant.parse("2026-06-15T23:00:00Z")), task("b", dueAt = Instant.parse("2026-06-16T01:00:00Z")))
        assertEquals(listOf("a"), TaskRules.tasksOn(tasks, LocalDate(2026, 6, 15), zone).map { it.id.value })
    }
}
