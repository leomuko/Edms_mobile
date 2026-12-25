package com.edmsplus.mobile.feature.tasks

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.TaskDetail
import com.edmsplus.mobile.core.navigation.TaskEdit
import com.edmsplus.mobile.feature.tasks.detail.TaskDetailRoute
import com.edmsplus.mobile.feature.tasks.edit.TaskEditArgs
import com.edmsplus.mobile.feature.tasks.edit.TaskEditRoute

/**
 * Navigation entries owned by feature:tasks. The task list itself is [TasksPane], hosted by the Work tab.
 */
fun EntryProviderScope<NavKey>.tasksEntries(navigator: AppNavigator) {
    entry<TaskDetail> { key -> TaskDetailRoute(key.taskId, navigator) }
    entry<TaskEdit> { key -> TaskEditRoute(TaskEditArgs(key.taskId, key.dueDate, key.fromMemoId), navigator) }
}
