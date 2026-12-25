package com.edmsplus.mobile.shared

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.SegmentedTab
import com.edmsplus.mobile.core.designsystem.components.SegmentedTabs
import com.edmsplus.mobile.core.designsystem.util.isCompactHeight
import com.edmsplus.mobile.core.domain.home.BadgeRepository
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.WorkFilter
import com.edmsplus.mobile.core.navigation.WorkPane
import com.edmsplus.mobile.core.navigation.WorkRoot
import com.edmsplus.mobile.feature.tasks.TasksPane
import com.edmsplus.mobile.feature.workflows.WorkflowsPane
import com.edmsplus.mobile.shared.resources.Res
import com.edmsplus.mobile.shared.resources.work_pane_tasks
import com.edmsplus.mobile.shared.resources.work_pane_workflows
import com.edmsplus.mobile.shared.resources.work_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** What the title bar would otherwise keep clear: the status bar and a side notch. */
private val LandscapeInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

/**
 * Work tab root: a title bar and a Workflows | Tasks switch above the pane each feature supplies.
 * [WorkRoot.pane] and [WorkRoot.filter] say what to open on; the filter belongs to that pane only.
 */
@Composable
internal fun WorkScreen(root: WorkRoot, navigator: AppNavigator) {
    // Saved by name so the choice survives process death on both platforms.
    var paneName by rememberSaveable { mutableStateOf(root.pane.name) }
    val pane = WorkPane.valueOf(paneName)
    val badges by koinInject<BadgeRepository>().let { repo -> remember(repo) { repo.counts() } }
        .collectAsStateWithLifecycle(NoBadges)

    val tabs = listOf(
        SegmentedTab(stringResource(Res.string.work_pane_workflows), badges.workflowsAwaiting),
        SegmentedTab(stringResource(Res.string.work_pane_tasks)),
    )

    // In landscape the switch already says where you are, and the title would cost a third of the list.
    val showTitle = !isCompactHeight()
    EdmsScaffold(
        topBar = { if (showTitle) EdmsTopBar(title = stringResource(Res.string.work_title)) },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Column(Modifier.padding(padding).then(if (showTitle) Modifier else Modifier.windowInsetsPadding(LandscapeInsets))) {
            SegmentedTabs(
                tabs = tabs,
                selectedIndex = WorkPane.entries.indexOf(pane),
                onSelect = { paneName = WorkPane.entries[it].name },
                modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm),
            )
            val filter = if (pane == root.pane) root.filter else WorkFilter.Default
            when (pane) {
                WorkPane.Workflows -> WorkflowsPane(navigator, Modifier.weight(1f), initialFilter = filter)
                WorkPane.Tasks -> TasksPane(navigator, Modifier.weight(1f), initialFilter = filter)
            }
        }
    }
}
