package com.edmsplus.mobile.feature.tasks.list

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.tasks.TaskAssignment
import com.edmsplus.mobile.core.domain.tasks.TaskStatus
import com.edmsplus.mobile.core.domain.tasks.TaskView
import com.edmsplus.mobile.core.navigation.TaskDetail
import com.edmsplus.mobile.core.navigation.TaskEdit
import com.edmsplus.mobile.feature.tasks.FakeSession
import com.edmsplus.mobile.feature.tasks.FakeTasks
import com.edmsplus.mobile.feature.tasks.task
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class TasksViewModelTest {
    private var time = Instant.parse("2026-06-10T12:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = time
    }
    private val tasks = FakeTasks(listOf(task("a", "Board pack"), task("b", "Certificates")))

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = TasksViewModel(tasks, FakeSession(), clock, TimeZone.UTC)

    @Test
    fun startsOnTodayWithTheSignedInUser() {
        val state = viewModel().state.value
        assertEquals(TaskView.TODAY, state.view)
        assertEquals(LocalDate(2026, 6, 10), state.today)
        assertEquals(1L, state.me?.value)
    }

    @Test
    fun loadsTasksForTheSelectedViewAndAssignment() {
        val vm = viewModel()
        vm.onAction(TasksAction.SelectView(TaskView.UPCOMING))
        vm.onAction(TasksAction.SelectAssignment(TaskAssignment.CREATED_BY_ME))
        assertEquals(Triple(TaskView.UPCOMING, TaskAssignment.CREATED_BY_ME, ""), tasks.queries.last())
    }

    @Test
    fun monthModeAsksForAllTasks() {
        val vm = viewModel()
        vm.onAction(TasksAction.SelectMode(TasksMode.Month))
        assertEquals(TaskView.ALL, tasks.queries.last().first)
        assertEquals(LocalDate(2026, 6, 10), vm.state.value.selectedDate)
    }

    @Test
    fun aSearchInTheListDoesNotHideTasksInTheMonth() {
        val vm = viewModel()
        vm.onAction(TasksAction.ChangeQuery("budget"))
        vm.onAction(TasksAction.SelectMode(TasksMode.Month))
        assertEquals("", tasks.queries.last().third)
        vm.onAction(TasksAction.SelectMode(TasksMode.List))
        assertEquals("budget", tasks.queries.last().third)
    }

    @Test
    fun completingTellsTheScreenSoItCanOfferUndo() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(TasksAction.Complete(tasks.all.value.first()))
            val effect = awaitItem()
            assertIs<TasksEffect.Completed>(effect)
            assertEquals(TaskId("a"), effect.taskId)
            assertEquals(TaskStatus.DONE, tasks.all.value.first().status)
        }
    }

    @Test
    fun undoReopensTheTask() {
        val vm = viewModel()
        vm.onAction(TasksAction.Complete(tasks.all.value.first()))
        vm.onAction(TasksAction.Undo(TaskId("a")))
        assertEquals(TaskStatus.TODO, tasks.all.value.first().status)
    }

    @Test
    fun aFailedCompleteReportsTheErrorAndFreesTheRow() = runTest {
        tasks.failNext = DataError.Offline
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(TasksAction.Complete(tasks.all.value.first()))
            assertEquals(TasksEffect.Failed(DataError.Offline), awaitItem())
        }
        assertEquals(emptySet(), vm.state.value.completing)
        assertEquals(TaskStatus.TODO, tasks.all.value.first().status)
    }

    @Test
    fun searchNarrowsTheList() {
        val vm = viewModel()
        vm.onAction(TasksAction.ChangeQuery("board"))
        assertEquals("board", tasks.queries.last().third)
    }

    @Test
    fun monthNavigationWrapsAcrossYears() {
        val vm = viewModel()
        repeat(7) { vm.onAction(TasksAction.NextMonth) }
        assertEquals(2027 to 1, vm.state.value.monthYear to vm.state.value.monthNumber)
        vm.onAction(TasksAction.ThisMonth)
        assertEquals(2026 to 6, vm.state.value.monthYear to vm.state.value.monthNumber)
    }

    @Test
    fun navigationActionsEmitKeys() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(TasksAction.OpenTask(TaskId("a")))
            assertEquals(TasksEffect.Navigate(TaskDetail("a")), awaitItem())
            vm.onAction(TasksAction.AddForDate(LocalDate(2026, 6, 20)))
            assertEquals(TasksEffect.Navigate(TaskEdit(dueDate = "2026-06-20")), awaitItem())
            vm.onAction(TasksAction.NewTask)
            assertEquals(TasksEffect.Navigate(TaskEdit()), awaitItem())
        }
    }

    @Test
    fun changingMonthSelectsItsFirstDayOrTodayInTheCurrentMonth() {
        val vm = viewModel()
        vm.onAction(TasksAction.SelectMode(TasksMode.Month))
        vm.onAction(TasksAction.SelectDate(LocalDate(2026, 6, 30)))
        vm.onAction(TasksAction.NextMonth)
        assertEquals(LocalDate(2026, 7, 1), vm.state.value.selectedDate)
        vm.onAction(TasksAction.PreviousMonth)
        assertEquals(LocalDate(2026, 6, 10), vm.state.value.selectedDate)
        vm.onAction(TasksAction.PreviousMonth)
        assertEquals(LocalDate(2026, 5, 1), vm.state.value.selectedDate)
    }

    @Test
    fun resumingOnANewDayMovesTodayAndAsksAgain() {
        val vm = viewModel()
        vm.onAction(TasksAction.SelectMode(TasksMode.Month))
        val asked = tasks.queries.size
        time = Instant.parse("2026-07-01T08:00:00Z")
        vm.onAction(TasksAction.Resumed)
        val state = vm.state.value
        assertEquals(LocalDate(2026, 7, 1), state.today)
        assertEquals(LocalDate(2026, 7, 1), state.selectedDate)
        assertEquals(7, state.monthNumber)
        assertEquals(time, state.now)
        assertEquals(asked + 1, tasks.queries.size)
    }

    @Test
    fun resumingKeepsADayTheUserPicked() {
        val vm = viewModel()
        vm.onAction(TasksAction.SelectDate(LocalDate(2026, 6, 20)))
        time = Instant.parse("2026-06-11T08:00:00Z")
        vm.onAction(TasksAction.Resumed)
        assertEquals(LocalDate(2026, 6, 11), vm.state.value.today)
        assertEquals(LocalDate(2026, 6, 20), vm.state.value.selectedDate)
    }

    @Test
    fun theAssignmentFilterIsCountedAndTheShownQueryFollowsIt() {
        val vm = viewModel()
        assertEquals(0, vm.state.value.activeFilterCount)
        vm.onAction(TasksAction.SelectAssignment(TaskAssignment.ASSIGNED_TO_ME))
        assertEquals(1, vm.state.value.activeFilterCount)
        assertEquals(TaskAssignment.ASSIGNED_TO_ME, vm.state.value.shownQuery?.assignment)
    }
}
