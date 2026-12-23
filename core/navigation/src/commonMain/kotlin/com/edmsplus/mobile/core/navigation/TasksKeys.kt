package com.edmsplus.mobile.core.navigation

import kotlinx.serialization.Serializable

/** feature:tasks. The task list and month view live in the Tasks pane of [WorkRoot]. */
@Serializable
data class TaskDetail(val taskId: String) : EdmsKey

/**
 * New or edit task. [taskId] null means create. [dueDate] is an ISO date (yyyy-MM-dd) used when adding
 * from the month view. [fromMemoId] prefills the task from a memo.
 */
@Serializable
data class TaskEdit(
    val taskId: String? = null,
    val dueDate: String? = null,
    val fromMemoId: String? = null,
) : EdmsKey
