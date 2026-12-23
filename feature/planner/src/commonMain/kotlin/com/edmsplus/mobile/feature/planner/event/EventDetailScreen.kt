package com.edmsplus.mobile.feature.planner.event

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsSwitchRow
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.MenuAction
import com.edmsplus.mobile.core.designsystem.components.OverflowMenu
import com.edmsplus.mobile.core.designsystem.components.PersonRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.EventId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.planner.CalendarEvent
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.planner.resources.*
import com.edmsplus.mobile.feature.planner.whenText
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun EventDetailScreen(
    state: EventDetailUiState,
    onAction: (EventDetailAction) -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val editLabel = stringResource(Res.string.planner_edit)
    val deleteLabel = stringResource(Res.string.planner_delete)
    EdmsScaffold(
        modifier = modifier,
        topBar = {
            EdmsTopBar(title = stringResource(Res.string.planner_event_title), onBack = onBack) {
                if (state.canEdit) {
                    OverflowMenu(
                        listOf(
                            MenuAction(editLabel, { onAction(EventDetailAction.Edit) }, EdmsIcons.Pencil),
                            MenuAction(deleteLabel, { onAction(EventDetailAction.AskDelete) }, EdmsIcons.Trash, true),
                        ),
                    )
                }
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        StateHost(
            state = state.event,
            onRetry = { onAction(EventDetailAction.Retry) },
            modifier = Modifier.padding(padding).fillMaxSize(),
            skeleton = { DetailSkeleton() },
        ) { EventContent(it) }
    }
    val event = (state.event as? LoadState.Content)?.value
    if (state.confirmingDelete && event != null) {
        ConfirmDialog(
            title = stringResource(Res.string.planner_delete_title),
            message = stringResource(Res.string.planner_delete_message, event.title),
            confirmLabel = stringResource(Res.string.planner_delete_confirm),
            onConfirm = { onAction(EventDetailAction.ConfirmDelete) },
            onDismiss = { onAction(EventDetailAction.CancelDelete) },
            destructive = true,
        )
    }
}

@Composable
private fun EventContent(event: CalendarEvent) {
    val side = Modifier.padding(horizontal = EdmsTheme.spacing.lg)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        Text(
            event.title,
            style = EdmsTheme.typography.title,
            color = EdmsTheme.colors.text,
            modifier = side.semantics { heading() },
        )
        Field(stringResource(Res.string.planner_when), whenText(event.startAt, event.endAt, event.allDay), side)
        event.location?.let { Field(stringResource(Res.string.planner_location), it, side) }
        if (event.description.isNotBlank()) {
            Field(stringResource(Res.string.planner_description), event.description, side)
        }
        SectionHeader(stringResource(Res.string.planner_organiser), side)
        PersonRow(remember(event.organizer) { event.organizer.toUi() })
        if (event.attendees.isNotEmpty()) {
            SectionHeader(stringResource(Res.string.planner_attendees), side)
            event.attendees.forEach { PersonRow(it.toUi()) }
        }
        EdmsSwitchRow(
            title = stringResource(Res.string.planner_google_title),
            subtitle = stringResource(Res.string.planner_google_subtitle),
            checked = false,
            onCheckedChange = {},
            enabled = false,
        )
    }
}

@Composable
private fun Field(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
        Text(label, style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
        Text(value, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)
    }
}

private fun previewState(): EventDetailUiState {
    val me = Person(UserNo(1), "Amara Okello", "amara.okello@example.com", "Operations Manager", "Operations", DepartmentId(1), 1)
    return EventDetailUiState(
        event = LoadState.Content(
            CalendarEvent(
                EventId("a"), "Quarterly planning", "Agree priorities for the next quarter.", "Boardroom",
                Instant.parse("2026-06-10T09:00:00Z"), Instant.parse("2026-06-10T11:00:00Z"), false, listOf(me), me,
            ),
        ),
        me = me.userNo,
    )
}

@Preview
@Composable
private fun EventDetailLightPreview() = EdmsTheme(darkTheme = false) {
    EventDetailScreen(previewState(), {}, {}, SnackbarHostState())
}

@Preview
@Composable
private fun EventDetailDarkPreview() = EdmsTheme(darkTheme = true) {
    EventDetailScreen(previewState(), {}, {}, SnackbarHostState())
}
