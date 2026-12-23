package com.edmsplus.mobile.feature.planner.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.DataErrorState
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsChip
import com.edmsplus.mobile.core.designsystem.components.EdmsFab
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.components.MonthCalendar
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.EventId
import com.edmsplus.mobile.core.domain.MeetingId
import com.edmsplus.mobile.core.domain.planner.CalendarEntry
import com.edmsplus.mobile.core.domain.planner.CalendarEntryType
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.feature.planner.PlannerRules
import com.edmsplus.mobile.feature.planner.filterLabel
import com.edmsplus.mobile.feature.planner.icon
import com.edmsplus.mobile.feature.planner.kindLabel
import com.edmsplus.mobile.feature.planner.resources.*
import com.edmsplus.mobile.feature.planner.tone
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun CalendarScreen(
    state: CalendarUiState,
    onAction: (CalendarAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    zone: TimeZone = TimeZoneContext.System.currentTimeZone(),
) {
    val visible = remember(state.entries, state.types) { state.visibleEntries }
    val markers = remember(visible, zone) {
        PlannerRules.markers(visible, zone).mapValues { (_, types) -> types.map { it.tone } }
    }
    val dayEntries = remember(visible, state.selected, zone) { PlannerRules.entriesOn(visible, state.selected, zone) }

    EdmsScaffold(
        modifier = modifier,
        topBar = {
            EdmsTopBar(title = stringResource(Res.string.planner_calendar_title), onBack = onBack) {
                EdmsIconButton(
                    icon = EdmsIcons.Users,
                    contentDescription = stringResource(Res.string.planner_meetings_open),
                    onClick = { onAction(CalendarAction.OpenMeetings) },
                )
            }
        },
        floatingActionButton = {
            EdmsFab(
                stringResource(Res.string.planner_new_event),
                EdmsIcons.Plus,
                onClick = { onAction(CalendarAction.AddEvent) },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item(key = "calendar") {
                MonthCalendar(
                    year = state.year,
                    month = state.month,
                    today = state.today,
                    selected = state.selected,
                    markers = markers,
                    onDateClick = { onAction(CalendarAction.SelectDate(it)) },
                    onPreviousMonth = { onAction(CalendarAction.PreviousMonth) },
                    onNextMonth = { onAction(CalendarAction.NextMonth) },
                    onToday = { onAction(CalendarAction.ThisMonth) },
                    modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
                )
            }
            item(key = "filters") {
                FlowRow(
                    Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
                ) {
                    CalendarEntryType.entries.forEach { type ->
                        EdmsChip(
                            label = type.filterLabel(),
                            selected = type in state.types,
                            onClick = { onAction(CalendarAction.ToggleType(type)) },
                            leadingIcon = type.icon,
                        )
                    }
                }
            }
            item(key = "day-header") {
                SectionHeader(DateText.date(state.selected), Modifier.padding(horizontal = EdmsTheme.spacing.lg))
            }
            when (val entries = state.entries) {
                LoadState.Loading -> item(key = "loading") { ListSkeleton(rows = 3) }
                is LoadState.Failed -> item(key = "failed") {
                    DataErrorState(entries.error, onRetry = { onAction(CalendarAction.Retry) })
                }
                is LoadState.Content -> {
                    if (dayEntries.isEmpty()) {
                        item(key = "day-empty") {
                            Text(
                                stringResource(Res.string.planner_day_empty),
                                modifier = Modifier.padding(EdmsTheme.spacing.lg),
                                style = EdmsTheme.typography.body,
                                color = EdmsTheme.colors.textMuted,
                            )
                        }
                    }
                    items(dayEntries, key = { it.stableKey() }) { entry ->
                        AgendaRow(entry, state.selected, zone) { onAction(CalendarAction.Open(entry)) }
                    }
                }
            }
        }
    }
}

private fun CalendarEntry.stableKey(): String = when (this) {
    is CalendarEntry.EventEntry -> "event-${eventId.value}"
    is CalendarEntry.TaskEntry -> "task-${taskId.value}"
    is CalendarEntry.MeetingEntry -> "meeting-${meetingId.value}"
}

@Composable
private fun AgendaRow(entry: CalendarEntry, day: LocalDate, zone: TimeZone, onClick: () -> Unit) {
    val first = PlannerRules.firstDay(entry.startAt, zone)
    val last = PlannerRules.lastDay(entry.startAt, entry.endAt, zone)
    val end = entry.endAt
    val time = when {
        entry.allDay -> stringResource(Res.string.planner_all_day)
        end == null -> DateText.time(entry.startAt, zone)
        else -> stringResource(
            Res.string.planner_time_range,
            DateText.time(entry.startAt, zone),
            DateText.time(end, zone),
        )
    }
    val span = if (first == last) {
        null
    } else {
        stringResource(Res.string.planner_day_of, first.daysUntil(day) + 1, first.daysUntil(last) + 1)
    }
    val location = when (entry) {
        is CalendarEntry.EventEntry -> entry.location
        is CalendarEntry.MeetingEntry -> entry.location
        is CalendarEntry.TaskEntry -> null
    }
    EdmsCard(
        modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.xs),
        onClick = onClick,
        contentPadding = PaddingValues(0.dp),
    ) {
        ListRow(
            title = entry.title,
            subtitle = listOfNotNull(entry.type.kindLabel(), time, span).joinToString(" \u00b7 "),
            meta = location,
            leading = { IconTile(entry.type.icon, tone = entry.type.tone) },
            trailing = if (entry is CalendarEntry.TaskEntry && entry.done) {
                { StatusPill(stringResource(Res.string.planner_done)) }
            } else {
                null
            },
        )
    }
}

private fun previewState(): CalendarUiState {
    val day = LocalDate(2026, 6, 10)
    return CalendarUiState(
        year = 2026,
        month = 6,
        today = day,
        selected = day,
        entries = LoadState.Content(
            listOf(
                CalendarEntry.EventEntry(
                    EventId("a"), "Office closed", Instant.parse("2026-06-10T00:00:00Z"),
                    Instant.parse("2026-06-12T00:00:00Z"), true, null,
                ),
                CalendarEntry.MeetingEntry(
                    MeetingId("b"), "Steering committee", Instant.parse("2026-06-10T09:00:00Z"),
                    Instant.parse("2026-06-10T10:00:00Z"), "Boardroom",
                ),
            ),
        ),
    )
}

@Preview
@Composable
private fun CalendarLightPreview() = EdmsTheme(darkTheme = false) {
    CalendarScreen(previewState(), {}, {}, zone = TimeZone.UTC)
}

@Preview
@Composable
private fun CalendarDarkPreview() = EdmsTheme(darkTheme = true) {
    CalendarScreen(previewState(), {}, {}, zone = TimeZone.UTC)
}
