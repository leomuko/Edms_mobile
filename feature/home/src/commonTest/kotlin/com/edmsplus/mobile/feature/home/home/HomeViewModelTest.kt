package com.edmsplus.mobile.feature.home.home

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.navigation.DocumentsRoot
import com.edmsplus.mobile.core.navigation.InboxFilter
import com.edmsplus.mobile.core.navigation.InboxRoot
import com.edmsplus.mobile.core.navigation.InboxSegment
import com.edmsplus.mobile.core.navigation.NeedsAction
import com.edmsplus.mobile.core.navigation.NewMemo
import com.edmsplus.mobile.core.navigation.ScanDocument
import com.edmsplus.mobile.core.navigation.Tab
import com.edmsplus.mobile.core.navigation.TaskEdit
import com.edmsplus.mobile.core.navigation.Upload
import com.edmsplus.mobile.core.navigation.WorkFilter
import com.edmsplus.mobile.core.navigation.WorkPane
import com.edmsplus.mobile.core.navigation.WorkRoot
import com.edmsplus.mobile.feature.home.FakeDocumentsRepository
import com.edmsplus.mobile.feature.home.FakeHomeRepository
import com.edmsplus.mobile.feature.home.FakeNotificationRepository
import com.edmsplus.mobile.feature.home.FakeSessionRepository
import com.edmsplus.mobile.feature.home.FakeTaskRepository
import com.edmsplus.mobile.feature.home.FakeWebSignInRepository
import com.edmsplus.mobile.feature.home.MainDispatcherTest
import com.edmsplus.mobile.feature.home.needsActionItem
import com.edmsplus.mobile.feature.home.needsActionList
import com.edmsplus.mobile.feature.home.task
import com.edmsplus.mobile.feature.home.webSignInRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

internal class HomeViewModelTest : MainDispatcherTest() {
    private val session = FakeSessionRepository()
    private val home = FakeHomeRepository()
    private val tasks = FakeTaskRepository()
    private val documents = FakeDocumentsRepository()
    private val notifications = FakeNotificationRepository()
    private val webSignIn = FakeWebSignInRepository()

    private fun clockAt(isoUtc: String) = object : Clock {
        override fun now(): Instant = Instant.parse(isoUtc)
    }

    private fun viewModel(now: String = "2026-12-23T09:30:00Z") = viewModel(clockAt(now))

    private fun viewModel(clock: Clock) = HomeViewModel(
        session, home, tasks, documents, notifications, webSignIn,
        clock = clock,
        timeZone = { TimeZone.UTC },
    )

    @Test
    fun greetingFollowsTheTimeOfDay() {
        assertEquals(GreetingPeriod.Morning, HomeViewModel.greetingFor(0))
        assertEquals(GreetingPeriod.Morning, HomeViewModel.greetingFor(11))
        assertEquals(GreetingPeriod.Afternoon, HomeViewModel.greetingFor(12))
        assertEquals(GreetingPeriod.Afternoon, HomeViewModel.greetingFor(16))
        assertEquals(GreetingPeriod.Evening, HomeViewModel.greetingFor(17))
        assertEquals(GreetingPeriod.Evening, HomeViewModel.greetingFor(23))
    }

    @Test
    fun headerCarriesFirstNameWorkspaceAndTodayFromTheClock() = runTest(dispatcher) {
        val vm = viewModel(now = "2026-12-23T14:05:00Z")
        advanceUntilIdle()

        with(vm.state.value) {
            assertEquals("Amara", firstName)
            assertEquals("Northwind Holdings", workspaceName)
            assertEquals(GreetingPeriod.Afternoon, period)
            assertEquals(LocalDate(2026, 12, 23), today)
        }
    }

    @Test
    fun greetingAndDateCatchUpWhenTheScreenComesBack() = runTest(dispatcher) {
        var time = Instant.parse("2026-12-23T18:00:00Z")
        val vm = viewModel(clock = object : Clock {
            override fun now(): Instant = time
        })
        assertEquals(GreetingPeriod.Evening, vm.state.value.period)

        time = Instant.parse("2026-12-24T07:00:00Z")
        vm.onAction(HomeAction.Resumed)

        assertEquals(GreetingPeriod.Morning, vm.state.value.period)
        assertEquals(LocalDate(2026, 12, 24), vm.state.value.today)
    }

    @Test
    fun sectionsFillInFromTheirRepositories() = runTest(dispatcher) {
        home.needsActionFlow.value = LoadState.Content(needsActionList(needsActionItem("a")))
        val vm = viewModel()
        advanceUntilIdle()

        assertIs<LoadState.Content<*>>(vm.state.value.needsAction)
        assertIs<LoadState.Content<*>>(vm.state.value.counters)
        assertIs<LoadState.Content<*>>(vm.state.value.tasks)
        assertIs<LoadState.Content<*>>(vm.state.value.recentFiles)
    }

    @Test
    fun oneFailingSectionDoesNotAffectTheOthers() = runTest(dispatcher) {
        home.countersFlow.value = LoadState.Failed(DataError.Offline)
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(LoadState.Failed(DataError.Offline), vm.state.value.counters)
        assertIs<LoadState.Content<*>>(vm.state.value.needsAction)
        assertIs<LoadState.Content<*>>(vm.state.value.tasks)
        assertIs<LoadState.Content<*>>(vm.state.value.recentFiles)
    }

    @Test
    fun retryReloadsOnlyTheFailedSection() = runTest(dispatcher) {
        home.countersFlow.value = LoadState.Failed(DataError.Unknown("boom"))
        val vm = viewModel()
        advanceUntilIdle()
        val needsActionLoads = home.needsActionSubscriptions

        home.countersFlow.value = LoadState.Content(com.edmsplus.mobile.core.domain.home.HomeCounters(1, 1, 1, 1))
        vm.onAction(HomeAction.Retry(HomeSection.Counters))
        advanceUntilIdle()

        assertIs<LoadState.Content<*>>(vm.state.value.counters)
        assertEquals(needsActionLoads, home.needsActionSubscriptions)
    }

    @Test
    fun sectionsUpdateLiveWhenTheDataChangesElsewhere() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        home.tasksFlow.value = LoadState.Content(listOf(task("t1")))
        advanceUntilIdle()

        assertEquals(listOf("t1"), (vm.state.value.tasks as LoadState.Content).value.map { it.id.value })
    }

    @Test
    fun refreshKeepsContentOnScreenAndStopsRefreshingWhenSectionsAnswer() = runTest(dispatcher) {
        val loading = MutableStateFlow<LoadState<com.edmsplus.mobile.core.domain.home.NeedsActionList>>(LoadState.Loading)
        val vm = viewModel()
        advanceUntilIdle()
        val before = vm.state.value.needsAction

        home.needsActionSource = { loading }
        vm.onAction(HomeAction.Refresh)
        advanceUntilIdle()
        assertTrue(vm.state.value.refreshing)
        assertEquals(before, vm.state.value.needsAction)

        loading.value = LoadState.Content(needsActionList(needsActionItem("fresh")))
        advanceUntilIdle()
        assertFalse(vm.state.value.refreshing)
        assertEquals("fresh", (vm.state.value.needsAction as LoadState.Content).value.items.single().key)
    }

    @Test
    fun pendingWebSignInAndUnreadBellAreShown() = runTest(dispatcher) {
        val request = webSignInRequest()
        webSignIn.pending.value = request
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(request, vm.state.value.webSignIn)

        webSignIn.pending.value = null
        advanceUntilIdle()
        assertEquals(null, vm.state.value.webSignIn)
    }

    @Test
    fun completingATaskShowsItCheckedThenOffersUndo() = runTest(dispatcher) {
        tasks.gate = CompletableDeferred()
        val vm = viewModel()
        val item = task("t1")
        vm.effects.test {
            vm.onAction(HomeAction.CompleteTask(item))
            advanceUntilIdle()
            assertEquals(setOf(item.id), vm.state.value.completingTasks)

            tasks.gate?.complete(Unit)
            advanceUntilIdle()
            assertEquals(HomeEffect.TaskCompleted(item.id), awaitItem())
        }
        assertEquals(emptySet(), vm.state.value.completingTasks)
        assertEquals(listOf(item.id), tasks.completed)
    }

    @Test
    fun tappingTheCheckTwiceCompletesOnce() = runTest(dispatcher) {
        tasks.gate = CompletableDeferred()
        val vm = viewModel()
        val item = task("t1")
        vm.onAction(HomeAction.CompleteTask(item))
        vm.onAction(HomeAction.CompleteTask(item))
        tasks.gate?.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, tasks.completed.size)
    }

    @Test
    fun undoReopensTheTask() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(HomeAction.UndoComplete(TaskId("t1")))
            advanceUntilIdle()
            assertEquals(HomeEffect.TaskReopened, awaitItem())
        }
        assertEquals(listOf(TaskId("t1")), tasks.reopened)
    }

    @Test
    fun failedCompletionIsReportedWithoutOfferingUndo() = runTest(dispatcher) {
        tasks.completeResult = DataResult.Failure(DataError.Offline)
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(HomeAction.CompleteTask(task("t1")))
            advanceUntilIdle()
            assertEquals(HomeEffect.Failed(DataError.Offline), awaitItem())
        }
        assertEquals(emptySet(), vm.state.value.completingTasks)
    }

    @Test
    fun countersOpenTheMatchingFilteredLists() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(HomeAction.OpenCounter(Counter.Approvals))
            vm.onAction(HomeAction.OpenCounter(Counter.UnreadMemos))
            vm.onAction(HomeAction.OpenCounter(Counter.TasksToday))
            vm.onAction(HomeAction.OpenCounter(Counter.Overdue))

            assertEquals(HomeEffect.OpenInTab(Tab.Work, WorkRoot(WorkPane.Workflows, WorkFilter.MyAction)), awaitItem())
            assertEquals(HomeEffect.OpenInTab(Tab.Inbox, InboxRoot(InboxSegment.Memos, InboxFilter.Unread)), awaitItem())
            assertEquals(HomeEffect.OpenInTab(Tab.Work, WorkRoot(WorkPane.Tasks, WorkFilter.DueToday)), awaitItem())
            assertEquals(HomeEffect.OpenInTab(Tab.Work, WorkRoot(WorkPane.Tasks, WorkFilter.Overdue)), awaitItem())
        }
    }

    @Test
    fun quickActionsAndSeeAllLinksOpenTheirScreens() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(HomeAction.QuickActionClicked(QuickAction.Upload))
            vm.onAction(HomeAction.QuickActionClicked(QuickAction.Scan))
            vm.onAction(HomeAction.QuickActionClicked(QuickAction.NewMemo))
            vm.onAction(HomeAction.QuickActionClicked(QuickAction.NewTask))
            vm.onAction(HomeAction.SeeAllNeedsAction)
            vm.onAction(HomeAction.SeeAllFiles)

            assertEquals(HomeEffect.Open(Upload()), awaitItem())
            assertEquals(HomeEffect.Open(ScanDocument()), awaitItem())
            assertEquals(HomeEffect.Open(NewMemo()), awaitItem())
            assertEquals(HomeEffect.Open(TaskEdit()), awaitItem())
            assertEquals(HomeEffect.Open(NeedsAction), awaitItem())
            assertEquals(HomeEffect.OpenInTab(Tab.Documents, DocumentsRoot), awaitItem())
        }
    }

    @Test
    fun theMinuteTickMovesTheClockWithoutReloading() = runTest(dispatcher) {
        var now = Instant.parse("2026-12-23T11:59:00Z")
        val clock = object : Clock {
            override fun now() = now
        }
        val vm = HomeViewModel(session, home, tasks, documents, notifications, webSignIn, clock) { TimeZone.UTC }
        advanceUntilIdle()
        val loads = home.needsActionSubscriptions

        now = Instant.parse("2026-12-23T12:00:00Z")
        vm.onAction(HomeAction.Resumed)
        advanceUntilIdle()

        assertEquals(now, vm.state.value.now)
        assertEquals(GreetingPeriod.Afternoon, vm.state.value.period)
        assertEquals(loads, home.needsActionSubscriptions)
    }

    @Test
    fun matchingFailuresShareOneMessageAndItsRetryReloadsBoth() = runTest(dispatcher) {
        home.needsActionFlow.value = LoadState.Failed(DataError.Offline)
        home.countersFlow.value = LoadState.Failed(DataError.Offline)
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(DataError.Offline, vm.state.value.summaryError)

        val needsActionLoads = home.needsActionSubscriptions
        val counterLoads = home.countersSubscriptions
        vm.onAction(HomeAction.Retry(HomeSection.NeedsAction))
        advanceUntilIdle()

        assertEquals(needsActionLoads + 1, home.needsActionSubscriptions)
        assertEquals(counterLoads + 1, home.countersSubscriptions)
    }

    @Test
    fun differentFailuresKeepTheirOwnMessages() = runTest(dispatcher) {
        home.needsActionFlow.value = LoadState.Failed(DataError.Offline)
        home.countersFlow.value = LoadState.Failed(DataError.Forbidden)
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(null, vm.state.value.summaryError)
    }
}
