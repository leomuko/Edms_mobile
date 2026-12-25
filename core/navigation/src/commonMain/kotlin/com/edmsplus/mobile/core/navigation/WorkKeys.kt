package com.edmsplus.mobile.core.navigation

import kotlinx.serialization.Serializable

/**
 * Work tab root: segmented Workflows | Tasks panes. The shell hosts it; feature:workflows and feature:tasks
 * supply the panes. [pane] is the pane to open on.
 */
@Serializable
data class WorkRoot(
    val pane: WorkPane = WorkPane.Workflows,
    val filter: WorkFilter = WorkFilter.Default,
) : TabRoot {
    override val tab: Tab get() = Tab.Work
}

@Serializable
enum class WorkPane { Workflows, Tasks }

/** Filter a pane opens with, for example from the Home counters. [Default] keeps the pane's own choice. */
@Serializable
enum class WorkFilter { Default, MyAction, DueToday, Overdue }
