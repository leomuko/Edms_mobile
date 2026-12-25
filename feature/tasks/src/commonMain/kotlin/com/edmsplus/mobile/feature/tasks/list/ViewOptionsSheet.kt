package com.edmsplus.mobile.feature.tasks.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsRadioRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.domain.tasks.TaskAssignment
import com.edmsplus.mobile.feature.tasks.TaskGrouping
import com.edmsplus.mobile.feature.tasks.resources.Res
import com.edmsplus.mobile.feature.tasks.resources.tasks_assignment_assigned_to_me
import com.edmsplus.mobile.feature.tasks.resources.tasks_assignment_created_by_me
import com.edmsplus.mobile.feature.tasks.resources.tasks_assignment_everyone
import com.edmsplus.mobile.feature.tasks.resources.tasks_group_by
import com.edmsplus.mobile.feature.tasks.resources.tasks_group_by_date
import com.edmsplus.mobile.feature.tasks.resources.tasks_group_by_priority
import com.edmsplus.mobile.feature.tasks.resources.tasks_group_by_status
import com.edmsplus.mobile.feature.tasks.resources.tasks_show
import com.edmsplus.mobile.feature.tasks.resources.tasks_view_options
import org.jetbrains.compose.resources.stringResource

/** "View" sheet: how the list is grouped and whose tasks it shows. Choices apply at once. */
@Composable
internal fun ViewOptionsSheet(
    grouping: TaskGrouping,
    assignment: TaskAssignment,
    showGrouping: Boolean,
    onGrouping: (TaskGrouping) -> Unit,
    onAssignment: (TaskAssignment) -> Unit,
    onDismiss: () -> Unit,
) {
    EdmsBottomSheet(onDismiss = onDismiss, title = stringResource(Res.string.tasks_view_options)) {
        if (showGrouping) {
            SectionHeader(stringResource(Res.string.tasks_group_by))
            Column(Modifier.selectableGroup()) {
                val options = listOf(
                    TaskGrouping.DATE to Res.string.tasks_group_by_date,
                    TaskGrouping.PRIORITY to Res.string.tasks_group_by_priority,
                    TaskGrouping.STATUS to Res.string.tasks_group_by_status,
                )
                options.forEach { (value, label) ->
                    EdmsRadioRow(stringResource(label), grouping == value, onClick = { onGrouping(value) })
                }
            }
        }
        SectionHeader(stringResource(Res.string.tasks_show))
        Column(Modifier.selectableGroup()) {
            val options = listOf(
                TaskAssignment.EVERYONE to Res.string.tasks_assignment_everyone,
                TaskAssignment.ASSIGNED_TO_ME to Res.string.tasks_assignment_assigned_to_me,
                TaskAssignment.CREATED_BY_ME to Res.string.tasks_assignment_created_by_me,
            )
            options.forEach { (value, label) ->
                EdmsRadioRow(stringResource(label), assignment == value, onClick = { onAssignment(value) })
            }
        }
    }
}
