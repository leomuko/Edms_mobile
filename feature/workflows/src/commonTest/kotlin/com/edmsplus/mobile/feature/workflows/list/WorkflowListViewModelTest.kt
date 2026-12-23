package com.edmsplus.mobile.feature.workflows.list

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.workflows.WorkflowFilter
import com.edmsplus.mobile.core.domain.workflows.WorkflowList
import com.edmsplus.mobile.core.domain.workflows.WorkflowPriority
import com.edmsplus.mobile.core.domain.workflows.WorkflowScope
import com.edmsplus.mobile.core.domain.workflows.WorkflowStatus
import com.edmsplus.mobile.core.navigation.WorkFilter
import com.edmsplus.mobile.feature.workflows.FakeWorkflows
import com.edmsplus.mobile.feature.workflows.workflow
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class WorkflowListViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the default opens on my action with no filter`() {
        val state = initialListState(WorkFilter.Default)
        assertEquals(WorkflowScope.MY_ACTION, state.scope)
        assertEquals(0, state.filter.activeCount)
    }

    @Test
    fun `my action from the shell selects the my action scope`() = runTest {
        val repo = FakeWorkflows()
        val vm = WorkflowListViewModel(repo, WorkFilter.MyAction)
        advanceUntilIdle()
        assertEquals(WorkflowScope.MY_ACTION, vm.state.value.scope)
        assertEquals(WorkflowScope.MY_ACTION, repo.listRequests.last().scope)
    }

    @Test
    fun `overdue from the shell applies the overdue status filter`() = runTest {
        val repo = FakeWorkflows()
        val vm = WorkflowListViewModel(repo, WorkFilter.Overdue)
        advanceUntilIdle()
        assertEquals(setOf(WorkflowStatus.OVERDUE), vm.state.value.filter.statuses)
        assertEquals(setOf(WorkflowStatus.OVERDUE), repo.listRequests.last().filter.statuses)
        assertEquals(1, vm.state.value.filter.activeCount)
    }

    @Test
    fun `choosing a chip asks for that scope and chip counts come from the repository`() = runTest {
        val repo = FakeWorkflows()
        val vm = WorkflowListViewModel(repo, WorkFilter.Default)
        vm.onAction(WorkflowListAction.ScopeSelected(WorkflowScope.COMPLETED))
        advanceUntilIdle()
        assertEquals(WorkflowScope.COMPLETED, repo.listRequests.last().scope)
        assertEquals(1, vm.state.value.counts[WorkflowScope.SENT_BACK])
    }

    @Test
    fun `typing waits for a pause before searching and trims the text`() = runTest {
        val repo = FakeWorkflows()
        val vm = WorkflowListViewModel(repo, WorkFilter.Default)
        advanceUntilIdle()
        val before = repo.listRequests.size
        vm.onAction(WorkflowListAction.QueryChanged("p"))
        vm.onAction(WorkflowListAction.QueryChanged(" pay "))
        advanceTimeBy(100)
        assertEquals(before, repo.listRequests.size)
        advanceUntilIdle()
        assertEquals(before + 1, repo.listRequests.size)
        assertEquals("pay", repo.listRequests.last().query)
    }

    @Test
    fun `old rows stay while the next list loads`() = runTest {
        val repo = FakeWorkflows()
        val source = MutableStateFlow<LoadState<WorkflowList>>(LoadState.Content(WorkflowList(listOf(workflow()), emptyMap())))
        repo.listOverride = source
        val vm = WorkflowListViewModel(repo, WorkFilter.Default)
        advanceUntilIdle()
        source.value = LoadState.Loading
        assertIs<LoadState.Content<WorkflowList>>(vm.state.value.content)
    }

    @Test
    fun `a failed load shows the error and keeps the last counts, retry asks again`() = runTest {
        val repo = FakeWorkflows()
        val source = MutableStateFlow<LoadState<WorkflowList>>(
            LoadState.Content(WorkflowList(emptyList(), mapOf(WorkflowScope.MY_ACTION to 4))),
        )
        repo.listOverride = source
        val vm = WorkflowListViewModel(repo, WorkFilter.Default)
        advanceUntilIdle()
        source.value = LoadState.Failed(DataError.Offline)
        assertEquals(LoadState.Failed(DataError.Offline), vm.state.value.content)
        assertEquals(4, vm.state.value.counts[WorkflowScope.MY_ACTION])

        val requests = repo.listRequests.size
        vm.onAction(WorkflowListAction.Retry)
        advanceUntilIdle()
        assertTrue(repo.listRequests.size > requests)
    }

    @Test
    fun `filters toggle, count and reset`() = runTest {
        val repo = FakeWorkflows()
        val vm = WorkflowListViewModel(repo, WorkFilter.Default)
        vm.onAction(WorkflowListAction.ToggleStatus(WorkflowStatus.SENT_BACK))
        vm.onAction(WorkflowListAction.TogglePriority(WorkflowPriority.HIGH))
        advanceUntilIdle()
        assertEquals(2, vm.state.value.filter.activeCount)
        assertEquals(setOf(WorkflowPriority.HIGH), repo.listRequests.last().filter.priorities)

        vm.onAction(WorkflowListAction.ToggleStatus(WorkflowStatus.SENT_BACK))
        assertEquals(1, vm.state.value.filter.activeCount)

        vm.onAction(WorkflowListAction.ResetFilters)
        advanceUntilIdle()
        assertEquals(WorkflowFilter(), vm.state.value.filter)
    }

    @Test
    fun `departments seen in results are offered in the filter sheet`() = runTest {
        val repo = FakeWorkflows()
        repo.items.value = listOf(workflow("a", department = "Legal"), workflow("b", department = "Finance"))
        val vm = WorkflowListViewModel(repo, WorkFilter.Default)
        advanceUntilIdle()
        assertEquals(listOf("Finance", "Legal"), vm.state.value.departments)
    }

    @Test
    fun `the shown list is re-identified on chip, search and filter changes but not on data updates`() = runTest {
        val repo = FakeWorkflows()
        val vm = WorkflowListViewModel(repo, WorkFilter.Default)
        advanceUntilIdle()
        val first = vm.state.value.resultsFor
        repo.items.value = listOf(workflow("new"))
        advanceUntilIdle()
        assertEquals(first, vm.state.value.resultsFor)

        val seen = mutableSetOf(first)
        vm.onAction(WorkflowListAction.ScopeSelected(WorkflowScope.ALL_INVOLVED))
        advanceUntilIdle()
        assertTrue(seen.add(vm.state.value.resultsFor))
        vm.onAction(WorkflowListAction.QueryChanged("new"))
        advanceUntilIdle()
        assertTrue(seen.add(vm.state.value.resultsFor))
        vm.onAction(WorkflowListAction.TogglePriority(WorkflowPriority.HIGH))
        advanceUntilIdle()
        assertTrue(seen.add(vm.state.value.resultsFor))
    }
}
