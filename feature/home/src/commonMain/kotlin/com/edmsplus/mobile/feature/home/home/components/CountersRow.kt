package com.edmsplus.mobile.feature.home.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.domain.home.HomeCounters
import com.edmsplus.mobile.feature.home.home.Counter
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_counter_approvals
import com.edmsplus.mobile.feature.home.resources.home_counter_overdue
import com.edmsplus.mobile.feature.home.resources.home_counter_tasks_today
import com.edmsplus.mobile.feature.home.resources.home_counter_unread_memos
import org.jetbrains.compose.resources.stringResource

/** Four numbers in a 2 by 2 grid, so labels still fit at large font sizes. */
@Composable
internal fun CountersRow(
    state: LoadState<HomeCounters>,
    onRetry: () -> Unit,
    onOpen: (Counter) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionContent(state, onRetry, modifier) { counters ->
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                CounterTile(counters.approvals, stringResource(Res.string.home_counter_approvals), false, { onOpen(Counter.Approvals) }, Modifier.weight(1f))
                CounterTile(counters.unreadMemos, stringResource(Res.string.home_counter_unread_memos), false, { onOpen(Counter.UnreadMemos) }, Modifier.weight(1f))
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                CounterTile(counters.tasksToday, stringResource(Res.string.home_counter_tasks_today), false, { onOpen(Counter.TasksToday) }, Modifier.weight(1f))
                CounterTile(counters.overdue, stringResource(Res.string.home_counter_overdue), counters.overdue > 0, { onOpen(Counter.Overdue) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CounterTile(value: Int, label: String, alert: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = EdmsTheme.colors
    EdmsCard(
        modifier = modifier.fillMaxHeight().semantics(mergeDescendants = true) { contentDescription = "$value $label" },
        onClick = onClick,
    ) {
        Text(
            value.toString(),
            style = EdmsTheme.typography.title,
            color = if (alert) colors.danger.content else colors.text,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Text(label, style = EdmsTheme.typography.bodySmall, color = colors.textMuted, modifier = Modifier.clearAndSetSemantics {})
    }
}
