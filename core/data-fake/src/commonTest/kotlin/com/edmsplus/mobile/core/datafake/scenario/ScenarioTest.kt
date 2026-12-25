package com.edmsplus.mobile.core.datafake.scenario

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.Latency
import com.edmsplus.mobile.core.datafake.Scenario
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.error
import com.edmsplus.mobile.core.datafake.state
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.communications.MemoFilter
import com.edmsplus.mobile.core.domain.tasks.TaskView
import com.edmsplus.mobile.core.domain.workflows.WorkflowScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class ScenarioTest {
    @Test
    fun `empty scenario returns empty lists and zero badges but single items still open`() = runTest {
        val env = Env(this, backgroundScope)
        env.demo.setScenario(Scenario.Empty)
        assertTrue(env.workflows.workflows(WorkflowScope.MY_ACTION).content().items.isEmpty())
        assertTrue(env.memos.memos(MemoFilter.INBOX).content().items.isEmpty())
        assertTrue(env.tasks.tasks(TaskView.ALL).content().items.isEmpty())
        assertTrue(env.notifications.notifications().content().isEmpty())
        assertTrue(env.documents.folder(FolderId.Root).content().let { it.folders.isEmpty() && it.files.isEmpty() })
        assertEquals(0, env.home.needsAction().content().total)
        assertEquals(0, env.badges.counts().first().notifications)
        assertEquals("Year-end", env.memos.memo(MemoId("memo-year-end")).content().subject.take(8))
        assertEquals("Send board pack", env.tasks.task(TaskId("task-board-pack")).content().title.take(15))
        env.demo.setScenario(Scenario.Normal)
        assertTrue(env.tasks.tasks(TaskView.ALL).content().items.isNotEmpty())
    }

    @Test
    fun `error scenario fails reads with Offline and actions fail once then succeed`() = runTest {
        val env = Env(this, backgroundScope)
        env.demo.setScenario(Scenario.Error)
        assertEquals(DataError.Offline, (env.tasks.tasks(TaskView.ALL).state() as LoadState.Failed).error)
        assertEquals(DataError.Offline, env.tasks.complete(TaskId("task-board-pack")).error())
        env.tasks.complete(TaskId("task-board-pack")).value()
        assertEquals(DataError.Offline, env.tasks.reopen(TaskId("task-board-pack")).error())
        env.tasks.reopen(TaskId("task-board-pack")).value()
    }

    @Test
    fun `no permission scenario is forbidden for reads and actions`() = runTest {
        val env = Env(this, backgroundScope)
        env.demo.setScenario(Scenario.NoPermission)
        assertEquals(DataError.Forbidden, (env.documents.folder(FolderId.Root).state() as LoadState.Failed).error)
        assertEquals(DataError.Forbidden, env.memos.acknowledge(MemoId("memo-year-end")).error())
    }

    @Test
    fun `switching the scenario re-emits on open flows`() = runTest {
        val env = Env(this, backgroundScope)
        env.tasks.tasks(TaskView.ALL).test {
            assertIs<LoadState.Content<*>>(awaitItem())
            env.demo.setScenario(Scenario.Empty)
            val empty = awaitItem()
            assertIs<LoadState.Content<com.edmsplus.mobile.core.domain.tasks.TaskList>>(empty)
            assertTrue(empty.value.items.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `with latency a read shows loading first and slow takes several seconds`() = runTest {
        val env = Env(this, backgroundScope, latency = Latency { if (it == Scenario.Slow) 3.seconds else 0.5.seconds })
        val started = testScheduler.currentTime
        env.tasks.tasks(TaskView.ALL).test {
            assertEquals(LoadState.Loading, awaitItem())
            assertIs<LoadState.Content<*>>(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(500, testScheduler.currentTime - started)
        env.demo.setScenario(Scenario.Slow)
        val slowStart = testScheduler.currentTime
        env.tasks.complete(TaskId("task-board-pack")).value()
        assertEquals(3000, testScheduler.currentTime - slowStart)
    }
}
