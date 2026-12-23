package com.edmsplus.mobile.feature.home.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.home.NeedsActionItem
import com.edmsplus.mobile.core.domain.home.NeedsActionList
import com.edmsplus.mobile.feature.home.common.NeedsActionRow
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_all_caught_up
import com.edmsplus.mobile.feature.home.resources.home_all_caught_up_message
import com.edmsplus.mobile.feature.home.resources.home_needs_action
import com.edmsplus.mobile.feature.home.resources.home_see_all_count
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun NeedsActionSection(
    state: LoadState<NeedsActionList>,
    now: Instant,
    zone: TimeZone,
    onRetry: () -> Unit,
    onSeeAll: () -> Unit,
    onOpen: (NeedsActionItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = (state as? LoadState.Content)?.value?.total ?: 0
    Column(modifier) {
        SectionHeader(
            title = stringResource(Res.string.home_needs_action),
            actionLabel = if (total > 0) stringResource(Res.string.home_see_all_count, total) else null,
            onAction = onSeeAll,
        )
        SectionContent(state, onRetry, skeletonRows = 3) { list ->
            if (list.items.isEmpty()) {
                CaughtUp()
            } else {
                EdmsCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    list.items.forEachIndexed { index, item ->
                        if (index > 0) EdmsDivider()
                        NeedsActionRow(item, now, zone, onClick = { onOpen(item) })
                    }
                }
            }
        }
    }
}

@Composable
private fun CaughtUp() {
    EdmsCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
            Icon(EdmsIcons.CircleCheck, contentDescription = null, tint = EdmsTheme.colors.success.content, modifier = Modifier.size(28.dp))
            Column {
                Text(stringResource(Res.string.home_all_caught_up), style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text)
                Text(stringResource(Res.string.home_all_caught_up_message), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
            }
        }
    }
}
