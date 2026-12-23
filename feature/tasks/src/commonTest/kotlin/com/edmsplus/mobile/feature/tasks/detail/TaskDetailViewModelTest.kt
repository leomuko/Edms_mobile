package com.edmsplus.mobile.feature.tasks.detail

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.tasks.TaskStatus
import com.edmsplus.mobile.feature.tasks.FakeSession
import com.edmsplus.mobile.feature.tasks.FakeTasks
import com.edmsplus.mobile.feature.tasks.task
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class TaskDetailViewModelTest {
    private val tasks = FakeTasks(listOf(task("a", "Board pack")))

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(id: String = "a") = TaskDetailViewModel(id, tasks, FakeSession())

    @Test
    fun loadsTheTask() {
        assertIs<LoadState.Content<*>>(viewModel().state.value.task)
    }

    @Test
    fun unknownTaskIsNotFound() {
        assertEquals(LoadState.Failed(DataError.NotFound), viewModel("zzz").state.value.task)
    }

    @Test
    fun completeThenReopenToggles() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(TaskDetailAction.ToggleDone)
            assertEquals(TaskDetailEffect.Message(TaskMessage.Completed), awaitItem())
            assertEquals(TaskStatus.DONE, tasks.all.value.single().status)
            vm.onAction(TaskDetailAction.ToggleDone)
            assertEquals(TaskDetailEffect.Message(TaskMessage.Reopened), awaitItem())
            assertEquals(TaskStatus.TODO, tasks.all.value.single().status)
        }
    }

    @Test
    fun deleteAsksFirstThenRemovesAndCloses() = runTest {
        val vm = viewModel()
        vm.onAction(TaskDetailAction.AskDelete)
        assertTrue(vm.state.value.confirmingDelete)
        vm.effects.test {
            vm.onAction(TaskDetailAction.ConfirmDelete)
            assertEquals(TaskDetailEffect.Deleted, awaitItem())
        }
        assertTrue(tasks.all.value.isEmpty())
    }

    @Test
    fun cancellingDeleteKeepsTheTask() {
        val vm = viewModel()
        vm.onAction(TaskDetailAction.AskDelete)
        vm.onAction(TaskDetailAction.CancelDelete)
        assertEquals(1, tasks.all.value.size)
        assertEquals(false, vm.state.value.confirmingDelete)
    }

    @Test
    fun duplicateCreatesACopyAndHandsItOver() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(TaskDetailAction.Duplicate("Copy of Board pack"))
            assertEquals(TaskDetailEffect.Duplicated("new-1"), awaitItem())
        }
        assertEquals("Copy of Board pack", tasks.created.single().title)
    }

    @Test
    fun duplicateKeepsTheCopiedTitleWithinTheLimit() {
        viewModel().onAction(TaskDetailAction.Duplicate("Copy of " + "a".repeat(120)))
        assertEquals(120, tasks.created.single().title.length)
    }

    @Test
    fun failedCompleteReportsErrorAndStaysOpen() = runTest {
        tasks.failNext = DataError.Offline
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(TaskDetailAction.ToggleDone)
            assertEquals(TaskDetailEffect.Failed(DataError.Offline), awaitItem())
        }
        assertEquals(false, vm.state.value.busy)
    }

    @Test
    fun commentIsKeptWhenSendingFails() = runTest {
        val vm = viewModel()
        vm.onAction(TaskDetailAction.CommentChanged("Done by Friday"))
        vm.effects.test {
            vm.onAction(TaskDetailAction.SendComment)
            assertEquals(TaskDetailEffect.Failed(DataError.Offline), awaitItem())
        }
        assertEquals("Done by Friday", vm.state.value.comment)
    }
}
