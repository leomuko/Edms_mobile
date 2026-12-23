package com.edmsplus.mobile.feature.planner.meetings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.CheckCircle
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsChip
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.PersonRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.domain.planner.Attendance
import com.edmsplus.mobile.core.domain.planner.Meeting
import com.edmsplus.mobile.core.domain.planner.MinutesStatus
import com.edmsplus.mobile.core.ui.BodyText
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.planner.label
import com.edmsplus.mobile.feature.planner.resources.*
import com.edmsplus.mobile.feature.planner.tone
import com.edmsplus.mobile.feature.planner.whenText
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

private val Side: Modifier
    @Composable get() = Modifier.padding(horizontal = EdmsTheme.spacing.lg)

@Composable
fun MeetingDetailScreen(
    state: MeetingDetailUiState,
    onAction: (MeetingDetailAction) -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val meeting = (state.meeting as? LoadState.Content)?.value
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(title = stringResource(Res.string.planner_meeting_title), onBack = onBack) },
        bottomBar = {
            if (meeting != null && MeetingRules.needsAcknowledgement(meeting.minutes)) {
                BottomActionBar {
                    EdmsButton(
                        text = stringResource(Res.string.planner_acknowledge),
                        onClick = { onAction(MeetingDetailAction.Acknowledge) },
                        modifier = Modifier.weight(1f),
                        loading = state.acknowledging,
                        enabled = !state.acknowledging,
                    )
                }
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        StateHost(
            state = state.meeting,
            onRetry = { onAction(MeetingDetailAction.Retry) },
            modifier = Modifier.padding(padding).fillMaxSize(),
            skeleton = { DetailSkeleton() },
        ) { MeetingContent(it, state, onAction) }
    }
}

@Composable
private fun MeetingContent(meeting: Meeting, state: MeetingDetailUiState, onAction: (MeetingDetailAction) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        Text(
            meeting.title,
            style = EdmsTheme.typography.title,
            color = EdmsTheme.colors.text,
            modifier = Side.semantics { heading() },
        )
        Text(
            whenText(meeting.startAt, meeting.endAt, allDay = false),
            style = EdmsTheme.typography.body,
            color = EdmsTheme.colors.text,
            modifier = Side,
        )
        meeting.location?.let { Text(it, Side, style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted) }
        SectionHeader(stringResource(Res.string.planner_chair), Side)
        PersonRow(meeting.chair.toUi())
        SectionHeader(stringResource(Res.string.planner_secretary), Side)
        PersonRow(meeting.secretary.toUi())
        AttendanceSection(meeting, state.savingAttendance, onAction)
        AgendaSection(meeting)
        SectionHeader(stringResource(Res.string.planner_participants), Side)
        meeting.participants.forEach { participant ->
            PersonRow(
                participant.person.toUi(),
                trailing = { StatusPill(participant.attendance.label(), tone = participant.attendance.tone) },
            )
        }
        MinutesSection(meeting)
        ActionsSection(meeting, state, onAction)
    }
}

@Composable
private fun AttendanceSection(meeting: Meeting, saving: Boolean, onAction: (MeetingDetailAction) -> Unit) {
    val allowed = MeetingRules.canChangeAttendance(meeting.minutes)
    SectionHeader(stringResource(Res.string.planner_your_attendance), Side)
    if (!allowed) {
        StatusPill(meeting.myAttendance.label(), Side, tone = meeting.myAttendance.tone)
        Note(stringResource(Res.string.planner_attendance_locked))
        return
    }
    FlowRow(Side, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
        Attendance.entries.forEach { option ->
            EdmsChip(
                label = option.label(),
                selected = meeting.myAttendance == option,
                onClick = { if (!saving) onAction(MeetingDetailAction.SetAttendance(option)) },
            )
        }
    }
}

@Composable
private fun AgendaSection(meeting: Meeting) {
    SectionHeader(stringResource(Res.string.planner_agenda), Side)
    if (meeting.agenda.isEmpty()) Note(stringResource(Res.string.planner_agenda_empty))
    meeting.agenda.forEachIndexed { index, item ->
        ListRow(
            title = "${index + 1}. ${item.title}",
            subtitle = item.presenter?.name,
            meta = item.minutes?.let { stringResource(Res.string.planner_agenda_minutes, it) },
        )
    }
}

@Composable
private fun MinutesSection(meeting: Meeting) {
    val minutes = meeting.minutes
    SectionHeader(stringResource(Res.string.planner_minutes), Side)
    StatusPill(minutes.status.label(), Side, tone = minutes.status.tone)
    when {
        minutes.status == MinutesStatus.PUBLISHED -> {
            BodyText(minutes.body, Side)
            minutes.acknowledgedAt?.let {
                Note(stringResource(Res.string.planner_acknowledged_on, DateText.date(it)))
            }
        }
        minutes.status != MinutesStatus.NONE -> Note(stringResource(Res.string.planner_minutes_hidden))
    }
}

@Composable
private fun ActionsSection(meeting: Meeting, state: MeetingDetailUiState, onAction: (MeetingDetailAction) -> Unit) {
    SectionHeader(stringResource(Res.string.planner_actions), Side)
    if (meeting.actions.isEmpty()) Note(stringResource(Res.string.planner_actions_empty))
    meeting.actions.forEach { action ->
        val due = action.dueAt?.let { stringResource(Res.string.planner_action_due, DateText.date(it)) }
        ListRow(
            title = action.text,
            subtitle = listOfNotNull(action.owner.name, due).joinToString(" \u00b7 "),
            leading = {
                CheckCircle(
                    checked = action.done,
                    onCheckedChange = { onAction(MeetingDetailAction.SetActionDone(action.id, it)) },
                    label = stringResource(Res.string.planner_action_toggle, action.text),
                    enabled = MeetingRules.canCompleteAction(action, state.me) && action.id !in state.busyActions,
                )
            },
        )
    }
}

@Composable
private fun Note(text: String) = Text(text, Side, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)

private val previewState = MeetingDetailUiState(meeting = LoadState.Content(previewMeeting()), me = previewPerson.userNo)

@Preview
@Composable
private fun MeetingDetailLightPreview() = EdmsTheme(darkTheme = false) {
    MeetingDetailScreen(previewState, {}, {}, SnackbarHostState())
}

@Preview
@Composable
private fun MeetingDetailDarkPreview() = EdmsTheme(darkTheme = true) {
    MeetingDetailScreen(previewState, {}, {}, SnackbarHostState())
}
