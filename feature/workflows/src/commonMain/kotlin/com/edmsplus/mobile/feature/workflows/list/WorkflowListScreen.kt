package com.edmsplus.mobile.feature.workflows.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.CardListSkeleton
import com.edmsplus.mobile.core.designsystem.components.ChipItem
import com.edmsplus.mobile.core.designsystem.components.CountBadge
import com.edmsplus.mobile.core.designsystem.components.DataErrorState
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsSearchField
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.FilterChipRow
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.isCompactHeight
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.workflows.WorkflowScope
import com.edmsplus.mobile.feature.workflows.list.components.WorkflowCard
import com.edmsplus.mobile.feature.workflows.list.components.WorkflowFilterSheet
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_clear_filters
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_all_message
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_all_title
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_completed_message
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_completed_title
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_created_message
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_created_title
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_filtered_message
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_filtered_title
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_my_action_message
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_my_action_title
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_passed_message
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_passed_title
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_sent_back_message
import com.edmsplus.mobile.feature.workflows.resources.wf_empty_sent_back_title
import com.edmsplus.mobile.feature.workflows.resources.wf_list_filters
import com.edmsplus.mobile.feature.workflows.resources.wf_list_filters_active
import com.edmsplus.mobile.feature.workflows.resources.wf_list_search
import com.edmsplus.mobile.feature.workflows.resources.wf_scope_all
import com.edmsplus.mobile.feature.workflows.resources.wf_scope_completed
import com.edmsplus.mobile.feature.workflows.resources.wf_scope_created_by_me
import com.edmsplus.mobile.feature.workflows.resources.wf_scope_my_action
import com.edmsplus.mobile.feature.workflows.resources.wf_scope_passed_through_me
import com.edmsplus.mobile.feature.workflows.resources.wf_scope_sent_back
import kotlin.time.Clock
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val BODY_FRACTION = 0.75f

@Composable
fun WorkflowListScreen(
    state: WorkflowListUiState,
    onAction: (WorkflowListAction) -> Unit,
    onOpen: (WorkflowId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // Back to the top when the chip, search or filter changes, but not when returning from a detail.
    var scrolledFor by rememberSaveable { mutableStateOf(state.resultsFor) }
    LaunchedEffect(state.resultsFor) {
        if (state.resultsFor != scrolledFor) {
            listState.scrollToItem(0)
            scrolledFor = state.resultsFor
        }
    }
    val formatter = remember { RelativeDateFormatter() }
    val now = remember(state.content) { Clock.System.now() }
    val compact = isCompactHeight()
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = EdmsTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        // Always the same sticky item, so rotating keeps the search field, its focus and its text. On a short
        // window it is moved up with the scroll and so behaves as an ordinary first row.
        stickyHeader(key = "header") {
            ListHeader(
                state,
                onAction,
                Modifier.graphicsLayer {
                    if (compact) {
                        translationY = -(if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else size.height)
                    }
                },
            )
        }
        when (val content = state.content) {
            LoadState.Loading -> item(key = "loading") {
                Box(Modifier.fillParentMaxHeight()) { CardListSkeleton(Modifier.padding(horizontal = EdmsTheme.spacing.lg)) }
            }
            is LoadState.Failed -> item(key = "failed") {
                DataErrorState(content.error, { onAction(WorkflowListAction.Retry) }, Modifier.fillParentMaxHeight(BODY_FRACTION))
            }
            is LoadState.Content -> if (content.value.items.isEmpty()) {
                item(key = "empty") { Box(Modifier.fillParentMaxHeight(BODY_FRACTION)) { EmptyList(state, onAction) } }
            } else {
                items(content.value.items, key = { it.id.value }) { workflow ->
                    WorkflowCard(
                        workflow,
                        formatter,
                        now,
                        onClick = { onOpen(workflow.id) },
                        modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
                    )
                }
            }
        }
    }
    if (state.filterSheetOpen) WorkflowFilterSheet(state.filter, state.departments, onAction)
}

@Composable
private fun ListHeader(state: WorkflowListUiState, onAction: (WorkflowListAction) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(EdmsTheme.colors.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EdmsSearchField(
                value = state.query,
                onValueChange = { onAction(WorkflowListAction.QueryChanged(it)) },
                modifier = Modifier.weight(1f),
                placeholder = stringResource(Res.string.wf_list_search),
            )
            FilterButton(state.filter.activeCount) { onAction(WorkflowListAction.OpenFilters) }
        }
        FilterChipRow(
            items = WorkflowScopes.map { ChipItem(it.name, stringResource(it.labelRes()), state.counts[it]) },
            selectedId = state.scope.name,
            onSelect = { id -> onAction(WorkflowListAction.ScopeSelected(WorkflowScope.valueOf(id))) },
            modifier = Modifier.padding(vertical = EdmsTheme.spacing.sm),
        )
    }
}

@Composable
private fun EmptyList(state: WorkflowListUiState, onAction: (WorkflowListAction) -> Unit) {
    if (state.isNarrowed) {
        EmptyState(
            title = stringResource(Res.string.wf_empty_filtered_title),
            message = stringResource(Res.string.wf_empty_filtered_message),
            icon = EdmsIcons.Search,
            actionLabel = stringResource(Res.string.wf_clear_filters),
            onAction = {
                onAction(WorkflowListAction.QueryChanged(""))
                onAction(WorkflowListAction.ResetFilters)
            },
        )
    } else {
        val (title, message) = state.scope.emptyRes()
        EmptyState(title = stringResource(title), message = stringResource(message), icon = EdmsIcons.Workflow)
    }
}

@Composable
private fun FilterButton(activeCount: Int, onClick: () -> Unit) {
    val description = if (activeCount > 0) {
        stringResource(Res.string.wf_list_filters_active, activeCount)
    } else {
        stringResource(Res.string.wf_list_filters)
    }
    Box(Modifier.semantics { contentDescription = description }) {
        EdmsIconButton(EdmsIcons.ListFilter, contentDescription = description, onClick = onClick)
        CountBadge(activeCount, Modifier.align(Alignment.TopEnd))
    }
}

private fun WorkflowScope.labelRes(): StringResource = when (this) {
    WorkflowScope.MY_ACTION -> Res.string.wf_scope_my_action
    WorkflowScope.SENT_BACK -> Res.string.wf_scope_sent_back
    WorkflowScope.CREATED_BY_ME -> Res.string.wf_scope_created_by_me
    WorkflowScope.PASSED_THROUGH_ME -> Res.string.wf_scope_passed_through_me
    WorkflowScope.COMPLETED -> Res.string.wf_scope_completed
    WorkflowScope.ALL_INVOLVED -> Res.string.wf_scope_all
}

private fun WorkflowScope.emptyRes(): Pair<StringResource, StringResource> = when (this) {
    WorkflowScope.MY_ACTION -> Res.string.wf_empty_my_action_title to Res.string.wf_empty_my_action_message
    WorkflowScope.SENT_BACK -> Res.string.wf_empty_sent_back_title to Res.string.wf_empty_sent_back_message
    WorkflowScope.CREATED_BY_ME -> Res.string.wf_empty_created_title to Res.string.wf_empty_created_message
    WorkflowScope.PASSED_THROUGH_ME -> Res.string.wf_empty_passed_title to Res.string.wf_empty_passed_message
    WorkflowScope.COMPLETED -> Res.string.wf_empty_completed_title to Res.string.wf_empty_completed_message
    WorkflowScope.ALL_INVOLVED -> Res.string.wf_empty_all_title to Res.string.wf_empty_all_message
}
