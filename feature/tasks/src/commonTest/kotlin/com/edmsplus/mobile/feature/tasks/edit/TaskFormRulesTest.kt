package com.edmsplus.mobile.feature.tasks.edit

import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.communications.MemoPriority
import com.edmsplus.mobile.core.domain.tasks.TaskPriority
import com.edmsplus.mobile.feature.tasks.memo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

class TaskFormRulesTest {
    private val start = Instant.parse("2026-06-10T09:00:00Z")

    @Test
    fun titleIsRequired() {
        assertEquals(TitleError.Required, TaskFormRules.validate(TaskForm(title = "  ")).title)
        assertNull(TaskFormRules.validate(TaskForm(title = "Pay run")).title)
    }

    @Test
    fun aTitleOverTheLimitIsRejected() {
        assertNull(TaskFormRules.validate(TaskForm(title = "a".repeat(120))).title)
        assertEquals(TitleError.TooLong, TaskFormRules.validate(TaskForm(title = "a".repeat(121))).title)
    }

    @Test
    fun aMadeUpTitleIsCutToTheLimit() {
        assertEquals("Copy of x", TaskFormRules.fitTitle("Copy of x"))
        assertEquals(120, TaskFormRules.fitTitle("a".repeat(128)).length)
        assertEquals("a".repeat(119), TaskFormRules.fitTitle("a".repeat(119) + " tail"))
        assertEquals("a".repeat(119), TaskFormRules.fitTitle("a".repeat(119) + "\uD83D\uDE00"))
    }

    @Test
    fun dueBeforeStartIsRejected() {
        val form = TaskForm(title = "x", startAt = start, dueAt = start.minusMinutes())
        assertEquals(DueError.BeforeStart, TaskFormRules.validate(form).due)
    }

    @Test
    fun dueAtOrAfterStartIsFine() {
        assertNull(TaskFormRules.validate(TaskForm(title = "x", startAt = start, dueAt = start)).due)
        assertNull(TaskFormRules.validate(TaskForm(title = "x", startAt = start)).due)
        assertNull(TaskFormRules.validate(TaskForm(title = "x", dueAt = start)).due)
    }

    @Test
    fun allDayKeepsTheDayAndDropsTheTime() {
        val form = TaskForm(title = "x", startAt = start, dueAt = Instant.parse("2026-06-12T17:30:00Z"))
        val allDay = TaskFormRules.withAllDay(form, true, TimeZone.UTC)
        assertEquals(Instant.parse("2026-06-10T00:00:00Z"), allDay.startAt)
        assertEquals(Instant.parse("2026-06-12T00:00:00Z"), allDay.dueAt)
    }

    @Test
    fun dayAddedFromTheMonthViewIsDueMidAfternoon() {
        assertEquals(Instant.parse("2026-06-20T17:00:00Z"), TaskFormRules.dueOnDate(LocalDate(2026, 6, 20), TimeZone.UTC))
    }

    @Test
    fun memoPrefillLinksTheMemoAndCarriesDueDateAndUrgency() {
        val due = Instant.parse("2026-06-30T10:00:00Z")
        val form = TaskFormRules.fromMemo(memo(subject = "Cut-off", priority = MemoPriority.URGENT, due = due))
        assertEquals("Cut-off", form.title)
        assertEquals(due, form.dueAt)
        assertEquals(TaskPriority.P1, form.priority)
        assertEquals(ItemTarget.Memo(MemoId("memo-1")), form.linkedItem?.target)
    }

    private fun Instant.minusMinutes() = Instant.fromEpochSeconds(epochSeconds - 60)
}
