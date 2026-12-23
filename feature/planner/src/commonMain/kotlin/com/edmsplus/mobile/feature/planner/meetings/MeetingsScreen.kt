package com.edmsplus.mobile.feature.planner.meetings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.SegmentedTab
import com.edmsplus.mobile.core.designsystem.components.SegmentedTabs
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.MeetingId
import com.edmsplus.mobile.core.domain.planner.Meeting
import com.edmsplus.mobile.core.domain.planner.MeetingTime
import com.edmsplus.mobile.core.domain.planner.MinutesStatus
import com.edmsplus.mobile.feature.planner.label
import com.edmsplus.mobile.feature.planner.resources.*
import com.edmsplus.mobile.feature.planner.tone
import com.edmsplus.mobile.feature.planner.whenText
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun MeetingsScreen(
    state: MeetingsUiState,
    onAction: (MeetingsAction) -> Unit,
    onOpen: (MeetingId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(title = stringResource(Res.string.planner_meetings_title), onBack = onBack) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SegmentedTabs(
                tabs = listOf(
                    SegmentedTab(stringResource(Res.string.planner_tab_upcoming)),
                    SegmentedTab(stringResource(Res.string.planner_tab_past)),
                ),
                selectedIndex = state.time.ordinal,
                onSelect = { onAction(MeetingsAction.SelectTime(MeetingTime.entries[it])) },
                modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm),
            )
            val past = state.shownTime == MeetingTime.PAST
            StateHost(
                state = state.meetings,
                onRetry = { onAction(MeetingsAction.Retry) },
                modifier = Modifier.fillMaxSize(),
                emptyWhen = { it.isEmpty() },
                empty = {
                    EmptyState(
                        title = stringResource(
                            if (past) Res.string.planner_no_past else Res.string.planner_no_upcoming,
                        ),
                        message = stringResource(
                            if (past) Res.string.planner_no_past_message else Res.string.planner_no_upcoming_message,
                        ),
                        icon = EdmsIcons.Users,
                    )
                },
            ) { list ->
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(EdmsTheme.spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
                ) {
                    items(list, key = { it.id.value }) { MeetingCard(it, past) { onOpen(it.id) } }
                }
            }
        }
    }
}

@Composable
private fun MeetingCard(meeting: Meeting, past: Boolean, onClick: () -> Unit) {
    EdmsCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            Text(
                meeting.title,
                style = EdmsTheme.typography.subheading,
                color = EdmsTheme.colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                whenText(meeting.startAt, meeting.endAt, allDay = false),
                style = EdmsTheme.typography.bodySmall,
                color = EdmsTheme.colors.textMuted,
            )
            meeting.location?.let {
                Text(it, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                StatusPill(meeting.myAttendance.label(), tone = meeting.myAttendance.tone)
                if (past && meeting.minutes.status != MinutesStatus.NONE) {
                    StatusPill(meeting.minutes.status.label(), tone = meeting.minutes.status.tone)
                }
            }
        }
    }
}

@Preview
@Composable
private fun MeetingsLightPreview() = EdmsTheme(darkTheme = false) {
    MeetingsScreen(MeetingsUiState(meetings = LoadState.Content(listOf(previewMeeting()))), {}, {}, {})
}

@Preview
@Composable
private fun MeetingsDarkPreview() = EdmsTheme(darkTheme = true) {
    MeetingsScreen(MeetingsUiState(meetings = LoadState.Content(listOf(previewMeeting()))), {}, {}, {})
}
