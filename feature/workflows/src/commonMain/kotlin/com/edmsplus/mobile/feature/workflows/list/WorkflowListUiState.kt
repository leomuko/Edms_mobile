package com.edmsplus.mobile.feature.workflows.list

import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.workflows.WorkflowFilter
import com.edmsplus.mobile.core.domain.workflows.WorkflowList
import com.edmsplus.mobile.core.domain.workflows.WorkflowPriority
import com.edmsplus.mobile.core.domain.workflows.WorkflowScope
import com.edmsplus.mobile.core.domain.workflows.WorkflowStatus
import com.edmsplus.mobile.core.domain.workflows.WorkflowType
import com.edmsplus.mobile.core.navigation.WorkFilter

/** Scope chips in the order they are shown. */
val WorkflowScopes: List<WorkflowScope> = listOf(
    WorkflowScope.MY_ACTION,
    WorkflowScope.SENT_BACK,
    WorkflowScope.CREATED_BY_ME,
    WorkflowScope.PASSED_THROUGH_ME,
    WorkflowScope.COMPLETED,
    WorkflowScope.ALL_INVOLVED,
)

data class WorkflowListUiState(
    val query: String = "",
    val scope: WorkflowScope = WorkflowScope.MY_ACTION,
    val filter: WorkflowFilter = WorkflowFilter(),
    val content: LoadState<WorkflowList> = LoadState.Loading,
    /** Last known chip counts. Kept while a new list loads and when it fails, so the chips do not jump. */
    val counts: Map<WorkflowScope, Int> = emptyMap(),
    /** Departments seen so far, for the filter sheet. */
    val departments: List<String> = emptyList(),
    val filterSheetOpen: Boolean = false,
    /** Identifies the chip, search and filter the shown rows belong to, so the list can return to the top when they change. */
    val resultsFor: String? = null,
) {
    val isNarrowed: Boolean get() = query.isNotBlank() || filter.activeCount > 0
}

sealed interface WorkflowListAction {
    data class QueryChanged(val query: String) : WorkflowListAction
    data class ScopeSelected(val scope: WorkflowScope) : WorkflowListAction
    data object OpenFilters : WorkflowListAction
    data object CloseFilters : WorkflowListAction
    data class ToggleStatus(val status: WorkflowStatus) : WorkflowListAction
    data class TogglePriority(val priority: WorkflowPriority) : WorkflowListAction
    data class ToggleType(val type: WorkflowType) : WorkflowListAction
    data class ToggleDepartment(val department: String) : WorkflowListAction
    data object ResetFilters : WorkflowListAction
    data object Retry : WorkflowListAction
}

/** What the pane starts on for a filter handed over by the shell (for example the Home counters). */
fun initialListState(filter: WorkFilter): WorkflowListUiState = when (filter) {
    WorkFilter.MyAction, WorkFilter.DueToday -> WorkflowListUiState(scope = WorkflowScope.MY_ACTION)
    WorkFilter.Overdue -> WorkflowListUiState(
        scope = WorkflowScope.MY_ACTION,
        filter = WorkflowFilter(statuses = setOf(WorkflowStatus.OVERDUE)),
    )
    WorkFilter.Default -> WorkflowListUiState()
}
