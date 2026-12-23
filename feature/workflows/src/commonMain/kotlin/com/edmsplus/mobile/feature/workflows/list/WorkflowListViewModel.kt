package com.edmsplus.mobile.feature.workflows.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.workflows.WorkflowFilter
import com.edmsplus.mobile.core.domain.workflows.WorkflowList
import com.edmsplus.mobile.core.domain.workflows.WorkflowRepository
import com.edmsplus.mobile.core.navigation.WorkFilter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SEARCH_DELAY_MS = 250L

class WorkflowListViewModel(
    private val workflows: WorkflowRepository,
    initialFilter: WorkFilter,
) : ViewModel() {
    private val _state = MutableStateFlow(initialListState(initialFilter))
    val state: StateFlow<WorkflowListUiState> = _state.asStateFlow()

    private val retries = MutableStateFlow(0)

    init {
        observeList()
    }

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private fun observeList() {
        val query = _state.map { it.query.trim() }.distinctUntilChanged()
            .debounce { if (it.isEmpty()) 0L else SEARCH_DELAY_MS }
        val scope = _state.map { it.scope }.distinctUntilChanged()
        val filter = _state.map { it.filter }.distinctUntilChanged()
        viewModelScope.launch {
            combine(query, scope, filter, retries) { q, s, f, _ -> Triple(q, s, f) }
                .flatMapLatest { (q, s, f) -> workflows.workflows(s, q, f).map { "$s|$q|$f" to it } }
                .collect { (request, result) -> onLoaded(request, result) }
        }
    }

    private fun onLoaded(request: String, result: LoadState<WorkflowList>) {
        _state.update { current ->
            when (result) {
                // Keep the old rows while the next ones load, so typing never flashes a skeleton.
                LoadState.Loading -> if (current.content is LoadState.Content) current else current.copy(content = result)
                is LoadState.Failed -> current.copy(content = result)
                is LoadState.Content -> current.copy(
                    content = result,
                    resultsFor = request,
                    counts = result.value.counts,
                    departments = (current.departments + result.value.items.map { it.department }).distinct().sorted(),
                )
            }
        }
    }

    fun onAction(action: WorkflowListAction) {
        when (action) {
            is WorkflowListAction.QueryChanged -> _state.update { it.copy(query = action.query) }
            is WorkflowListAction.ScopeSelected -> _state.update { it.copy(scope = action.scope) }
            WorkflowListAction.OpenFilters -> _state.update { it.copy(filterSheetOpen = true) }
            WorkflowListAction.CloseFilters -> _state.update { it.copy(filterSheetOpen = false) }
            is WorkflowListAction.ToggleStatus -> editFilter { it.copy(statuses = it.statuses.toggled(action.status)) }
            is WorkflowListAction.TogglePriority -> editFilter { it.copy(priorities = it.priorities.toggled(action.priority)) }
            is WorkflowListAction.ToggleType -> editFilter { it.copy(types = it.types.toggled(action.type)) }
            is WorkflowListAction.ToggleDepartment -> editFilter { it.copy(departments = it.departments.toggled(action.department)) }
            WorkflowListAction.ResetFilters -> editFilter { WorkflowFilter() }
            WorkflowListAction.Retry -> {
                _state.update { it.copy(content = LoadState.Loading) }
                retries.update { it + 1 }
            }
        }
    }

    private fun editFilter(change: (WorkflowFilter) -> WorkflowFilter) =
        _state.update { it.copy(filter = change(it.filter)) }
}

private fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item
