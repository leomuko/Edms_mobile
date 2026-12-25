package com.edmsplus.mobile.feature.websignin.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.websignin.WebSignInDevice
import com.edmsplus.mobile.core.navigation.BackupCodes
import com.edmsplus.mobile.core.navigation.EdmsKey
import com.edmsplus.mobile.core.navigation.OfflineCode
import com.edmsplus.mobile.core.navigation.WebSignInDevices
import com.edmsplus.mobile.core.navigation.WebSignInHistory
import com.edmsplus.mobile.core.navigation.WebSignInSetup
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.feature.websignin.previewOverview
import com.edmsplus.mobile.feature.websignin.resources.Res
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_backup_codes
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_devices
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_devices_count
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_history
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_off_intro
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_off_step1
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_off_step2
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_off_step3
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_off_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_offline_code
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_on
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_phone
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_set_up
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_since
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_turn_off
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_turn_off_confirm
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_turn_off_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_overview_turn_off_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun OverviewScreen(
    state: OverviewUiState,
    onAction: (OverviewAction) -> Unit,
    onBack: () -> Unit,
    onNavigate: (EdmsKey) -> Unit,
    snackbar: SnackbarHostState,
) {
    val isOff = (state.data as? LoadState.Content)?.value?.enabled == false
    EdmsScaffold(
        topBar = { EdmsTopBar(stringResource(Res.string.websignin_overview_title), onBack = onBack) },
        snackbarHost = { EdmsSnackbarHost(snackbar) },
        bottomBar = {
            if (state.offerOfflineCode) {
                BottomActionBar {
                    EdmsButton(
                        stringResource(Res.string.websignin_overview_offline_code),
                        { onNavigate(OfflineCode) },
                        Modifier.weight(1f),
                        leadingIcon = EdmsIcons.KeyRound,
                    )
                }
            } else if (isOff) {
                BottomActionBar {
                    EdmsButton(stringResource(Res.string.websignin_overview_set_up), { onNavigate(WebSignInSetup) }, Modifier.weight(1f))
                }
            }
        },
    ) { padding ->
        StateHost(state.data, onRetry = { onAction(OverviewAction.Retry) }, modifier = Modifier.padding(padding)) { data ->
            if (data.enabled) {
                EnabledContent(data, state.turningOff, onAction, onNavigate)
            } else {
                DisabledContent()
            }
        }
    }
    if (state.confirmingTurnOff) {
        ConfirmDialog(
            title = stringResource(Res.string.websignin_overview_turn_off_title),
            message = stringResource(Res.string.websignin_overview_turn_off_message),
            confirmLabel = stringResource(Res.string.websignin_overview_turn_off_confirm),
            onConfirm = { onAction(OverviewAction.TurnOffConfirmed) },
            onDismiss = { onAction(OverviewAction.TurnOffDismissed) },
            destructive = true,
        )
    }
}

@Composable
private fun DisabledContent() {
    val spacing = EdmsTheme.spacing
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = spacing.lg, vertical = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        IconTile(EdmsIcons.ShieldCheck, size = 56.dp)
        Text(
            stringResource(Res.string.websignin_overview_off_title),
            style = EdmsTheme.typography.title,
            color = EdmsTheme.colors.text,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(Res.string.websignin_overview_off_intro), style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted)
        EdmsCard {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                Step(1, stringResource(Res.string.websignin_overview_off_step1))
                Step(2, stringResource(Res.string.websignin_overview_off_step2))
                Step(3, stringResource(Res.string.websignin_overview_off_step3))
            }
        }
    }
}

@Composable
private fun Step(number: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md), verticalAlignment = Alignment.Top) {
        StatusPill(number.toString(), tone = Tone.Info)
        Text(text, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun EnabledContent(
    data: OverviewData,
    turningOff: Boolean,
    onAction: (OverviewAction) -> Unit,
    onNavigate: (EdmsKey) -> Unit,
) {
    val spacing = EdmsTheme.spacing
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = spacing.lg)) {
        Column(Modifier.padding(horizontal = spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            StatusPill(stringResource(Res.string.websignin_overview_on), tone = Tone.Success, icon = EdmsIcons.ShieldCheck)
            data.enrolledAt?.let {
                Text(
                    stringResource(Res.string.websignin_overview_since, DateText.date(it)),
                    style = EdmsTheme.typography.bodySmall,
                    color = EdmsTheme.colors.textMuted,
                )
            }
            data.thisPhone?.let { PhoneCard(it) }
        }
        Column(Modifier.padding(top = spacing.lg)) {
            NavRow(EdmsIcons.KeyRound, stringResource(Res.string.websignin_overview_offline_code), null) { onNavigate(OfflineCode) }
            EdmsDivider()
            NavRow(
                EdmsIcons.Smartphone,
                stringResource(Res.string.websignin_overview_devices),
                pluralStringResource(Res.plurals.websignin_overview_devices_count, data.deviceCount, data.deviceCount),
            ) { onNavigate(WebSignInDevices) }
            EdmsDivider()
            NavRow(EdmsIcons.ClipboardList, stringResource(Res.string.websignin_overview_backup_codes), null) { onNavigate(BackupCodes) }
            EdmsDivider()
            NavRow(EdmsIcons.History, stringResource(Res.string.websignin_overview_history), null) { onNavigate(WebSignInHistory) }
        }
        EdmsButton(
            stringResource(Res.string.websignin_overview_turn_off),
            { onAction(OverviewAction.TurnOffClicked) },
            Modifier.fillMaxWidth().padding(horizontal = spacing.lg).padding(top = spacing.xl),
            style = ButtonStyle.Danger,
            loading = turningOff,
        )
    }
}

@Composable
private fun PhoneCard(device: WebSignInDevice) {
    EdmsCard(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md), verticalAlignment = Alignment.CenterVertically) {
            IconTile(EdmsIcons.Smartphone, tone = Tone.Success)
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.websignin_overview_phone), style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text)
                Text(device.platform, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
            }
        }
    }
}

@Composable
private fun NavRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    ListRow(
        title = title,
        subtitle = subtitle,
        leading = { IconTile(icon, tone = Tone.Neutral) },
        trailing = { Icon(EdmsIcons.ChevronRight, contentDescription = null, tint = EdmsTheme.colors.textMuted) },
        onClick = onClick,
    )
}

@Preview
@Composable
private fun OverviewLightPreview() = EdmsTheme(darkTheme = false) {
    OverviewScreen(OverviewUiState(LoadState.Content(previewOverview)), {}, {}, {}, remember { SnackbarHostState() })
}

@Preview
@Composable
private fun OverviewDarkPreview() = EdmsTheme(darkTheme = true) {
    OverviewScreen(OverviewUiState(LoadState.Content(previewOverview)), {}, {}, {}, remember { SnackbarHostState() })
}
