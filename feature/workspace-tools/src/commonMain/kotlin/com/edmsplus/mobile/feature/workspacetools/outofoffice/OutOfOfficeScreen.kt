package com.edmsplus.mobile.feature.workspacetools.outofoffice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsFab
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.DelegationId
import com.edmsplus.mobile.core.domain.tools.Delegate
import com.edmsplus.mobile.core.domain.tools.Delegation
import com.edmsplus.mobile.core.domain.tools.DelegationStatus
import com.edmsplus.mobile.core.domain.tools.Delegations
import com.edmsplus.mobile.core.domain.tools.WorkType
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.feature.workspacetools.previewPerson
import com.edmsplus.mobile.feature.workspacetools.resources.*
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun Delegate.name(): String = when (this) {
    is Delegate.User -> person.name
    is Delegate.ByRole -> stringResource(Res.string.tools_everyone_role, role.name)
}

@Composable
fun OutOfOfficeScreen(
    state: OutOfOfficeUiState,
    onAction: (OutOfOfficeAction) -> Unit,
    onNew: () -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    EdmsScaffold(
        topBar = { EdmsTopBar(title = stringResource(Res.string.tools_ooo_title), onBack = onBack) },
        floatingActionButton = {
            EdmsFab(stringResource(Res.string.tools_ooo_new), EdmsIcons.Plus, onClick = onNew)
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        StateHost(
            state = state.delegations,
            onRetry = { onAction(OutOfOfficeAction.Retry) },
            modifier = Modifier.padding(padding).fillMaxSize(),
            emptyWhen = { it.active.isEmpty() && it.upcoming.isEmpty() && it.past.isEmpty() },
            empty = {
                EmptyState(
                    title = stringResource(Res.string.tools_ooo_empty),
                    message = stringResource(Res.string.tools_ooo_empty_message),
                    icon = EdmsIcons.Plane,
                )
            },
        ) { delegations -> DelegationList(delegations, state.busy, onAction) }
    }
    state.ending?.let { ending ->
        ConfirmDialog(
            title = stringResource(Res.string.tools_end_title),
            message = stringResource(Res.string.tools_end_message, ending.delegate.name()),
            confirmLabel = stringResource(Res.string.tools_end_now),
            onConfirm = { onAction(OutOfOfficeAction.ConfirmEnd) },
            onDismiss = { onAction(OutOfOfficeAction.CancelEnd) },
        )
    }
}

@Composable
private fun DelegationList(delegations: Delegations, busy: Boolean, onAction: (OutOfOfficeAction) -> Unit) {
    val active = stringResource(Res.string.tools_ooo_active)
    val upcoming = stringResource(Res.string.tools_ooo_upcoming)
    val past = stringResource(Res.string.tools_ooo_past)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        item(key = "status") {
            val current = delegations.active.firstOrNull()
            if (current == null) {
                InfoBanner(stringResource(Res.string.tools_ooo_in_office))
            } else {
                InfoBanner(
                    stringResource(
                        Res.string.tools_ooo_active_banner,
                        DateText.dateTime(current.validUntil),
                        current.delegate.name(),
                    ),
                    tone = Tone.Warning,
                )
            }
        }
        section(active, delegations.active) { DelegationCard(it, busy) { onAction(OutOfOfficeAction.AskEnd(it)) } }
        section(upcoming, delegations.upcoming) { DelegationCard(it, busy, onEnd = null) }
        section(past, delegations.past) { DelegationCard(it, busy, onEnd = null) }
    }
}

private fun LazyListScope.section(
    title: String,
    list: List<Delegation>,
    row: @Composable (Delegation) -> Unit,
) {
    if (list.isEmpty()) return
    item(key = title) { SectionHeader(title) }
    items(list, key = { it.id.value }) { row(it) }
}

@Composable
private fun DelegationCard(delegation: Delegation, busy: Boolean, onEnd: (() -> Unit)?) {
    val names = WorkType.entries.filter { it in delegation.coverage }.map {
        stringResource(
            when (it) {
                WorkType.WORKFLOW -> Res.string.tools_cover_workflows
                WorkType.MEMO -> Res.string.tools_cover_memos
                WorkType.TASK -> Res.string.tools_cover_tasks
            },
        )
    }
    EdmsCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
            Text(delegation.delegate.name(), style = EdmsTheme.typography.subheading, color = EdmsTheme.colors.text)
            Text(
                stringResource(
                    Res.string.tools_period,
                    DateText.dateTime(delegation.validFrom),
                    DateText.dateTime(delegation.validUntil),
                ),
                style = EdmsTheme.typography.bodySmall,
                color = EdmsTheme.colors.text,
            )
            Text(
                stringResource(Res.string.tools_covers, names.joinToString(", ")),
                style = EdmsTheme.typography.bodySmall,
                color = EdmsTheme.colors.textMuted,
            )
            delegation.note?.let {
                Text(it, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
            }
            if (onEnd != null) {
                EdmsButton(
                    text = stringResource(Res.string.tools_end_now),
                    onClick = onEnd,
                    style = ButtonStyle.Secondary,
                    enabled = !busy,
                )
            }
        }
    }
}

private val previewState = OutOfOfficeUiState(
    delegations = LoadState.Content(
        Delegations(
            active = listOf(
                Delegation(
                    DelegationId("d"), previewPerson, Delegate.User(previewPerson), WorkType.entries.toSet(),
                    Instant.parse("2026-06-10T08:00:00Z"), Instant.parse("2026-06-17T17:00:00Z"), "On leave",
                    DelegationStatus.ACTIVE,
                ),
            ),
            upcoming = emptyList(),
            past = emptyList(),
        ),
    ),
)

@Preview
@Composable
private fun OutOfOfficeLightPreview() = EdmsTheme(darkTheme = false) {
    OutOfOfficeScreen(previewState, {}, {}, {}, SnackbarHostState())
}

@Preview
@Composable
private fun OutOfOfficeDarkPreview() = EdmsTheme(darkTheme = true) {
    OutOfOfficeScreen(previewState, {}, {}, {}, SnackbarHostState())
}
