package com.edmsplus.mobile.feature.tasks.edit

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.tasks.TaskPriority
import com.edmsplus.mobile.feature.tasks.Colleague
import com.edmsplus.mobile.feature.tasks.FakeDirectory
import com.edmsplus.mobile.feature.tasks.FakeMemos
import com.edmsplus.mobile.feature.tasks.FakeSession
import com.edmsplus.mobile.feature.tasks.FakeTasks
import com.edmsplus.mobile.feature.tasks.Me
import com.edmsplus.mobile.feature.tasks.memo
import com.edmsplus.mobile.feature.tasks.task
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class TaskEditViewModelTest {
    private val tasks = FakeTasks(listOf(task("a", "Board pack", dueAt = Instant.parse("2026-06-10T09:00:00Z"))))
    private val memos = FakeMemos(listOf(memo(due = Instant.parse("2026-07-01T08:00:00Z"))))

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(args: TaskEditArgs = TaskEditArgs(null, null, null)) =
        TaskEditViewModel(args, tasks, memos, FakeDirectory(), FakeSession(), TimeZone.UTC)

    @Test
    fun newTaskStartsAssignedToTheUserAndWithoutChanges() {
        val state = viewModel().state.value
        assertEquals(listOf(UserNo(1)), state.form.assignees)
        assertFalse(state.hasChanges)
        assertEquals(LoadState.Content(Unit), state.load)
    }

    @Test
    fun dueDateFromTheMonthViewPrefillsTheDueTime() {
        val state = viewModel(TaskEditArgs(null, "2026-06-20", null)).state.value
        assertEquals(Instant.parse("2026-06-20T17:00:00Z"), state.form.dueAt)
    }

    @Test
    fun memoPrefillsTitleLinkAndKeepsTheUserAsAssignee() {
        val state = viewModel(TaskEditArgs(null, null, "memo-1")).state.value
        assertEquals("Year-end close", state.form.title)
        assertEquals(TaskPriority.P2, state.form.priority)
        assertEquals("memo-1", (state.form.linkedItem?.target as com.edmsplus.mobile.core.domain.ItemTarget.Memo).id.value)
        assertEquals(listOf(UserNo(1)), state.form.assignees)
        assertFalse(state.hasChanges)
    }

    @Test
    fun peopleThatFailToLoadCanBeRetried() {
        val directory = FakeDirectory(failure = DataError.Offline)
        val vm = TaskEditViewModel(TaskEditArgs(null, null, null), tasks, memos, directory, FakeSession(), TimeZone.UTC)
        assertEquals(LoadState.Failed(DataError.Offline), vm.state.value.people)
        directory.failure = null
        vm.onAction(TaskEditAction.RetryPeople)
        assertEquals(LoadState.Content(listOf(Me, Colleague)), vm.state.value.people)
    }

    @Test
    fun missingMemoShowsAnErrorWithRetry() {
        val state = viewModel(TaskEditArgs(null, null, "nope")).state.value
        assertEquals(LoadState.Failed(DataError.NotFound), state.load)
    }

    @Test
    fun editingLoadsTheExistingTask() {
        val state = viewModel(TaskEditArgs("a", null, null)).state.value
        assertEquals("Board pack", state.form.title)
        assertTrue(state.isEdit)
    }

    @Test
    fun savingWithoutATitleShowsTheErrorAndSavesNothing() {
        val vm = viewModel()
        vm.onAction(TaskEditAction.Save)
        assertEquals(TitleError.Required, vm.state.value.errors.title)
        assertTrue(tasks.created.isEmpty())
    }

    @Test
    fun errorClearsLiveOnceTheFieldIsFixed() {
        val vm = viewModel()
        vm.onAction(TaskEditAction.Save)
        vm.onAction(TaskEditAction.TitleChanged("Pay run"))
        assertEquals(null, vm.state.value.errors.title)
    }

    @Test
    fun dueBeforeStartBlocksSaving() {
        val vm = viewModel()
        vm.onAction(TaskEditAction.TitleChanged("Pay run"))
        vm.onAction(TaskEditAction.StartChanged(Instant.parse("2026-06-10T10:00:00Z")))
        vm.onAction(TaskEditAction.DueChanged(Instant.parse("2026-06-10T09:00:00Z")))
        vm.onAction(TaskEditAction.Save)
        assertEquals(DueError.BeforeStart, vm.state.value.errors.due)
        assertTrue(tasks.created.isEmpty())
    }

    @Test
    fun savingANewTaskTrimsAndCreatesIt() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(TaskEditAction.TitleChanged("  Pay run  "))
            vm.onAction(TaskEditAction.Save)
            assertEquals(TaskEditEffect.Saved(created = true), awaitItem())
        }
        assertEquals("Pay run", tasks.created.single().title)
        assertFalse(vm.state.value.hasChanges)
    }

    @Test
    fun savingAnEditUpdatesTheTask() = runTest {
        val vm = viewModel(TaskEditArgs("a", null, null))
        vm.effects.test {
            vm.onAction(TaskEditAction.TitleChanged("Board pack v2"))
            vm.onAction(TaskEditAction.Save)
            assertEquals(TaskEditEffect.Saved(created = false), awaitItem())
        }
        assertEquals("Board pack v2", tasks.updated.single().second.title)
    }

    @Test
    fun aFailedSaveKeepsTheFormAndReportsTheError() = runTest {
        tasks.failNext = DataError.Offline
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(TaskEditAction.TitleChanged("Pay run"))
            vm.onAction(TaskEditAction.Save)
            assertEquals(TaskEditEffect.Failed(DataError.Offline), awaitItem())
        }
        assertEquals("Pay run", vm.state.value.form.title)
        assertFalse(vm.state.value.saving)
    }

    @Test
    fun leavingWithChangesAsksFirstAndWithoutChangesJustCloses() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(TaskEditAction.Back)
            assertEquals(TaskEditEffect.Close, awaitItem())
            vm.onAction(TaskEditAction.TitleChanged("x"))
            vm.onAction(TaskEditAction.Back)
            assertTrue(vm.state.value.confirmingDiscard)
            vm.onAction(TaskEditAction.KeepEditing)
            assertFalse(vm.state.value.confirmingDiscard)
            vm.onAction(TaskEditAction.Back)
            vm.onAction(TaskEditAction.ConfirmDiscard)
            assertIs<TaskEditEffect.Close>(awaitItem())
        }
    }

    @Test
    fun allDayDropsTheTimeOfDay() {
        val vm = viewModel()
        vm.onAction(TaskEditAction.DueChanged(Instant.parse("2026-06-12T17:30:00Z")))
        vm.onAction(TaskEditAction.AllDayChanged(true))
        assertEquals(Instant.parse("2026-06-12T00:00:00Z"), vm.state.value.form.dueAt)
    }
}
