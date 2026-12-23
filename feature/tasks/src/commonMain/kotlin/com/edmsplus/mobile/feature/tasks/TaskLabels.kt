package com.edmsplus.mobile.feature.tasks

import androidx.compose.runtime.Composable
import com.edmsplus.mobile.core.domain.tasks.TaskPriority
import com.edmsplus.mobile.core.domain.tasks.TaskStatus
import com.edmsplus.mobile.feature.tasks.resources.Res
import com.edmsplus.mobile.feature.tasks.resources.tasks_priority_p1
import com.edmsplus.mobile.feature.tasks.resources.tasks_priority_p2
import com.edmsplus.mobile.feature.tasks.resources.tasks_priority_p3
import com.edmsplus.mobile.feature.tasks.resources.tasks_priority_p4
import com.edmsplus.mobile.feature.tasks.resources.tasks_status_done
import com.edmsplus.mobile.feature.tasks.resources.tasks_status_in_progress
import com.edmsplus.mobile.feature.tasks.resources.tasks_status_todo
import org.jetbrains.compose.resources.stringResource

@Composable
fun TaskPriority.label(): String = stringResource(
    when (this) {
        TaskPriority.P1 -> Res.string.tasks_priority_p1
        TaskPriority.P2 -> Res.string.tasks_priority_p2
        TaskPriority.P3 -> Res.string.tasks_priority_p3
        TaskPriority.P4 -> Res.string.tasks_priority_p4
    },
)

@Composable
fun TaskStatus.label(): String = stringResource(
    when (this) {
        TaskStatus.TODO -> Res.string.tasks_status_todo
        TaskStatus.IN_PROGRESS -> Res.string.tasks_status_in_progress
        TaskStatus.DONE -> Res.string.tasks_status_done
    },
)
