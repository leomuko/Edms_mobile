package com.edmsplus.mobile.feature.websignin.history

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.websignin.SignInHistoryEntry
import com.edmsplus.mobile.core.domain.websignin.SignInOutcome
import com.edmsplus.mobile.feature.websignin.previewHistory
import com.edmsplus.mobile.feature.websignin.resources.Res
import com.edmsplus.mobile.feature.websignin.resources.websignin_history_approved
import com.edmsplus.mobile.feature.websignin.resources.websignin_history_denied
import com.edmsplus.mobile.feature.websignin.resources.websignin_history_empty
import com.edmsplus.mobile.feature.websignin.resources.websignin_history_empty_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_history_expired
import com.edmsplus.mobile.feature.websignin.resources.websignin_history_on_os
import com.edmsplus.mobile.feature.websignin.resources.websignin_history_reported
import com.edmsplus.mobile.feature.websignin.resources.websignin_history_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun HistoryScreen(state: LoadState<List<SignInHistoryEntry>>, onRetry: () -> Unit, onBack: () -> Unit) {
    val formatter = remember { RelativeDateFormatter() }
    EdmsScaffold(topBar = { EdmsTopBar(stringResource(Res.string.websignin_history_title), onBack = onBack) }) { padding ->
        StateHost(
            state = state,
            onRetry = onRetry,
            modifier = Modifier.padding(padding),
            emptyWhen = { it.isEmpty() },
            empty = {
                EmptyState(
                    stringResource(Res.string.websignin_history_empty),
                    message = stringResource(Res.string.websignin_history_empty_message),
                    icon = EdmsIcons.History,
                )
            },
        ) { entries ->
            LazyColumn(contentPadding = PaddingValues(vertical = EdmsTheme.spacing.sm)) {
                items(entries, key = { it.id }) { entry -> HistoryRow(entry, formatter.format(entry.at)) }
            }
        }
    }
}

@Composable
private fun HistoryRow(entry: SignInHistoryEntry, time: String) {
    val look = entry.outcome.look()
    ListRow(
        title = stringResource(Res.string.websignin_history_on_os, entry.browser, entry.os),
        subtitle = "${entry.location} · $time",
        leading = { IconTile(look.icon, tone = look.tone) },
        trailing = { StatusPill(stringResource(look.label), tone = look.tone) },
    )
}

private class OutcomeLook(
    val label: StringResource,
    val icon: ImageVector,
    val tone: Tone,
)

private fun SignInOutcome.look() = when (this) {
    SignInOutcome.APPROVED -> OutcomeLook(Res.string.websignin_history_approved, EdmsIcons.CircleCheck, Tone.Success)
    SignInOutcome.DENIED -> OutcomeLook(Res.string.websignin_history_denied, EdmsIcons.Ban, Tone.Neutral)
    SignInOutcome.REPORTED -> OutcomeLook(Res.string.websignin_history_reported, EdmsIcons.ShieldAlert, Tone.Danger)
    SignInOutcome.EXPIRED -> OutcomeLook(Res.string.websignin_history_expired, EdmsIcons.Hourglass, Tone.Warning)
}

@Preview
@Composable
private fun HistoryLightPreview() = EdmsTheme(darkTheme = false) {
    HistoryScreen(LoadState.Content(previewHistory), {}, {})
}

@Preview
@Composable
private fun HistoryDarkPreview() = EdmsTheme(darkTheme = true) {
    HistoryScreen(LoadState.Content(previewHistory), {}, {})
}
