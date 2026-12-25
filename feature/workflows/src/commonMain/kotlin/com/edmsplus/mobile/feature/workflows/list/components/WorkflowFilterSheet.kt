package com.edmsplus.mobile.feature.workflows.list.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsChip
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.domain.workflows.WorkflowFilter
import com.edmsplus.mobile.core.domain.workflows.WorkflowPriority
import com.edmsplus.mobile.core.domain.workflows.WorkflowStatus
import com.edmsplus.mobile.core.domain.workflows.WorkflowType
import com.edmsplus.mobile.feature.workflows.label
import com.edmsplus.mobile.feature.workflows.list.WorkflowListAction
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_filter_department
import com.edmsplus.mobile.feature.workflows.resources.wf_filter_priority
import com.edmsplus.mobile.feature.workflows.resources.wf_filter_reset
import com.edmsplus.mobile.feature.workflows.resources.wf_filter_show_results
import com.edmsplus.mobile.feature.workflows.resources.wf_filter_status
import com.edmsplus.mobile.feature.workflows.resources.wf_filter_type
import com.edmsplus.mobile.feature.workflows.resources.wf_list_filters
import org.jetbrains.compose.resources.stringResource

/** Status, priority, type and department. Choices apply as they are made, so there is nothing to confirm. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkflowFilterSheet(
    filter: WorkflowFilter,
    departments: List<String>,
    onAction: (WorkflowListAction) -> Unit,
) {
    EdmsBottomSheet(onDismiss = { onAction(WorkflowListAction.CloseFilters) }, title = stringResource(Res.string.wf_list_filters)) {
        FilterGroup(stringResource(Res.string.wf_filter_status)) {
            WorkflowStatus.entries.forEach { status ->
                EdmsChip(status.label(), status in filter.statuses, { onAction(WorkflowListAction.ToggleStatus(status)) })
            }
        }
        FilterGroup(stringResource(Res.string.wf_filter_priority)) {
            WorkflowPriority.entries.forEach { priority ->
                EdmsChip(priority.label(), priority in filter.priorities, { onAction(WorkflowListAction.TogglePriority(priority)) })
            }
        }
        FilterGroup(stringResource(Res.string.wf_filter_type)) {
            WorkflowType.entries.forEach { type ->
                EdmsChip(type.label(), type in filter.types, { onAction(WorkflowListAction.ToggleType(type)) })
            }
        }
        if (departments.isNotEmpty()) {
            FilterGroup(stringResource(Res.string.wf_filter_department)) {
                departments.forEach { department ->
                    EdmsChip(department, department in filter.departments, { onAction(WorkflowListAction.ToggleDepartment(department)) })
                }
            }
        }
        Row(
            Modifier.padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
        ) {
            EdmsButton(
                stringResource(Res.string.wf_filter_reset),
                onClick = { onAction(WorkflowListAction.ResetFilters) },
                modifier = Modifier.weight(1f),
                style = ButtonStyle.Secondary,
                enabled = filter.activeCount > 0,
            )
            EdmsButton(
                stringResource(Res.string.wf_filter_show_results),
                onClick = { onAction(WorkflowListAction.CloseFilters) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroup(title: String, chips: @Composable () -> Unit) {
    SectionHeader(title, Modifier.padding(horizontal = EdmsTheme.spacing.lg))
    FlowRow(
        modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { chips() }
}
