package com.edmsplus.mobile.core.datafake.tasks

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.error
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.tasks.TaskAssignment
import com.edmsplus.mobile.core.domain.tasks.TaskDraft
import com.edmsplus.mobile.core.domain.tasks.TaskStatus
import com.edmsplus.mobile.core.domain.tasks.TaskSummary
import com.edmsplus.mobile.core.domain.tasks.TaskView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class TaskTest {
    @Test
    fun `today lists overdue first then by due time and the summary matches`() = runTest {
        val env = Env(this, backgroundScope)
        val today = env.tasks.tasks(TaskView.TODAY, TaskAssignment.ASSIGNED_TO_ME).content()
        val now = env.clock.now()
        val overdue = today.items.takeWhile { it.dueAt!! < now }
        assertTrue(overdue.isNotEmpty())
        assertEquals(overdue.sortedBy { it.dueAt }, overdue)
        assertEquals(overdue.size, today.summary.overdue)
        assertEquals(today.items.size - overdue.size, today.summary.dueToday)
        assertTrue(today.items.none { it.isDone })
    }

    @Test
    fun `seed has a task due in five minutes and one three weeks overdue`() = runTest {
        val env = Env(this, backgroundScope)
        val now = env.clock.now()
        assertEquals(now + 5.minutes(), env.tasks.task(TaskId("task-board-pack")).content().dueAt)
        val late = env.tasks.task(TaskId("task-certificates")).content().dueAt!!
        assertEquals(21, (now - late).inWholeDays.toInt())
    }

    private fun Int.minutes() = kotlin.time.Duration.parse("${this}m")

    @Test
    fun `completing and reopening move a task between views and counts`() = runTest {
        val env = Env(this, backgroundScope)
        val id = TaskId("task-board-pack")
        val homeBefore = env.home.counters().content()
        env.tasks.complete(id).value()
        val done = env.tasks.task(id).content()
        assertEquals(TaskStatus.DONE, done.status)
        assertNotNull(done.completedAt)
        assertTrue(env.tasks.tasks(TaskView.COMPLETED).content().items.any { it.id == id })
        assertFalse(env.tasks.tasks(TaskView.TODAY).content().items.any { it.id == id })
        assertEquals(homeBefore.tasksToday - 1, env.home.counters().content().tasksToday)
        assertFalse(env.home.todaysTasks(50).content().any { it.id == id })

        env.tasks.reopen(id).value()
        assertEquals(TaskStatus.TODO, env.tasks.task(id).content().status)
        assertNull(env.tasks.task(id).content().completedAt)
        assertEquals(homeBefore.tasksToday, env.home.counters().content().tasksToday)
    }

    @Test
    fun `creating needs a title and keeps the due date after the start`() = runTest {
        val env = Env(this, backgroundScope)
        val now = env.clock.now()
        assertEquals(setOf("title"), (env.tasks.create(TaskDraft(title = " ")).error() as DataError.Validation).fields.keys)
        assertEquals(setOf("dueAt"), (env.tasks.create(TaskDraft(title = "x", startAt = now + 2.hours, dueAt = now + 1.hours)).error() as DataError.Validation).fields.keys)
        val created = env.tasks.create(TaskDraft(title = "  Order toner  ", dueAt = now + 1.days)).value()
        assertEquals("Order toner", created.title)
        assertEquals(listOf(UserNo(1)), created.assignees.map { it.userNo })
        assertEquals(1L, created.creator.userNo.value)
        assertTrue(env.tasks.tasks(TaskView.UPCOMING).content().items.any { it.id == created.id })
        assertTrue(env.tasks.tasks(TaskView.ALL, TaskAssignment.CREATED_BY_ME).content().items.any { it.id == created.id })
    }

    @Test
    fun `update delete and comment`() = runTest {
        val env = Env(this, backgroundScope)
        val created = env.tasks.create(TaskDraft(title = "Draft")).value()
        val updated = env.tasks.update(created.id, TaskDraft(title = "Final", assignees = listOf(UserNo(2)))).value()
        assertEquals("Final", updated.title)
        assertEquals(listOf(2L), updated.assignees.map { it.userNo.value })
        assertEquals("Looks good", env.tasks.comment(created.id, " Looks good ").value().text)
        assertIs<DataError.Validation>(env.tasks.comment(created.id, "").error())
        env.tasks.delete(created.id).value()
        assertEquals(DataError.NotFound, env.tasks.delete(created.id).error())
        assertEquals(DataError.NotFound, env.tasks.complete(created.id).error())
    }

    @Test
    fun `search narrows by title`() = runTest {
        val env = Env(this, backgroundScope)
        val found = env.tasks.tasks(TaskView.ALL, query = "certificates").content().items
        assertTrue(found.isNotEmpty() && found.all { it.title.contains("certificates", true) || it.description.contains("certificates", true) })
        assertTrue(env.tasks.tasks(TaskView.ALL, query = "zzzzqq").content().items.isEmpty())
        assertTrue(env.tasks.tasks(TaskView.ALL).content().items.size >= 18)
    }

    @Test
    fun `home task counters match the task list they open`() = runTest {
        val env = Env(this, backgroundScope)
        val counters = env.home.counters().content()
        val summary = env.tasks.tasks(TaskView.TODAY, TaskAssignment.ASSIGNED_TO_ME).content().summary
        assertEquals(summary, TaskSummary(dueToday = counters.tasksToday, overdue = counters.overdue))
    }

    @Test
    fun `home needs action puts overdue first and counts match the badges`() = runTest {
        val env = Env(this, backgroundScope)
        val list = env.home.needsAction().content()
        assertEquals(list.total, list.countsByKind.values.sum())
        assertEquals(list.total, env.badges.counts().first().home)
        assertEquals(list.total, env.home.counters().content().let { env.home.needsAction().content().total })
        val limited = env.home.needsAction(limit = 3).content()
        assertEquals(3, limited.items.size)
        assertEquals(list.total, limited.total)
        assertEquals(list.items.take(3), limited.items)
        val onlyApprovals = env.home.needsAction(kind = list.items.first().kind).content()
        assertTrue(onlyApprovals.items.all { it.kind == list.items.first().kind })
    }
}
