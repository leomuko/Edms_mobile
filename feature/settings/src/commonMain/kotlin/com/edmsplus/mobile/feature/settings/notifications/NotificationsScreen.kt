package com.edmsplus.mobile.feature.settings.notifications

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsRadioRow
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsSwitchRow
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.profile.NotificationCategory
import com.edmsplus.mobile.core.domain.profile.NotificationPreferences
import com.edmsplus.mobile.core.platform.NotificationPermissionStatus
import com.edmsplus.mobile.feature.settings.previewNotificationPreferences
import com.edmsplus.mobile.feature.settings.resources.Res
import com.edmsplus.mobile.feature.settings.resources.notifications_approvals
import com.edmsplus.mobile.feature.settings.resources.notifications_blocked_message
import com.edmsplus.mobile.feature.settings.resources.notifications_blocked_title
import com.edmsplus.mobile.feature.settings.resources.notifications_end
import com.edmsplus.mobile.feature.settings.resources.notifications_letters
import com.edmsplus.mobile.feature.settings.resources.notifications_memos
import com.edmsplus.mobile.feature.settings.resources.notifications_mentions
import com.edmsplus.mobile.feature.settings.resources.notifications_open_settings
import com.edmsplus.mobile.feature.settings.resources.notifications_overnight
import com.edmsplus.mobile.feature.settings.resources.notifications_push
import com.edmsplus.mobile.feature.settings.resources.notifications_push_off_note
import com.edmsplus.mobile.feature.settings.resources.notifications_push_subtitle
import com.edmsplus.mobile.feature.settings.resources.notifications_quiet
import com.edmsplus.mobile.feature.settings.resources.notifications_quiet_subtitle
import com.edmsplus.mobile.feature.settings.resources.notifications_start
import com.edmsplus.mobile.feature.settings.resources.notifications_tasks
import com.edmsplus.mobile.feature.settings.resources.notifications_title
import com.edmsplus.mobile.feature.settings.resources.notifications_types
import com.edmsplus.mobile.feature.settings.resources.notifications_web_sign_in
import com.edmsplus.mobile.feature.settings.resources.notifications_web_sign_in_why
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun NotificationsScreen(
    state: NotificationsUiState,
    permission: NotificationPermissionStatus,
    onAction: (NotificationsAction) -> Unit,
    onPushToggle: (Boolean) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(stringResource(Res.string.notifications_title), onBack = onBack) },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        StateHost(
            state = state.prefs,
            onRetry = { onAction(NotificationsAction.Retry) },
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) { prefs ->
            Content(prefs, permission, onAction, onPushToggle, onOpenSystemSettings)
        }
    }
}

@Composable
private fun Content(
    prefs: NotificationPreferences,
    permission: NotificationPermissionStatus,
    onAction: (NotificationsAction) -> Unit,
    onPushToggle: (Boolean) -> Unit,
    onOpenSystemSettings: () -> Unit,
) {
    var picking by remember { mutableStateOf<QuietTimePicker?>(null) }
    val pushOn = NotificationRules.pushActive(prefs, permission)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (NotificationRules.needsSystemSettings(prefs, permission)) {
            InfoBanner(
                text = stringResource(Res.string.notifications_blocked_message),
                title = stringResource(Res.string.notifications_blocked_title),
                tone = Tone.Warning,
                modifier = Modifier.padding(EdmsTheme.spacing.lg),
                actionLabel = stringResource(Res.string.notifications_open_settings),
                onAction = onOpenSystemSettings,
            )
        }
        EdmsSwitchRow(
            title = stringResource(Res.string.notifications_push),
            subtitle = stringResource(Res.string.notifications_push_subtitle),
            checked = pushOn,
            onCheckedChange = onPushToggle,
            icon = EdmsIcons.BellRing,
        )
        SectionHeader(stringResource(Res.string.notifications_types), Modifier.padding(horizontal = EdmsTheme.spacing.lg))
        NotificationRules.Categories.forEach { category ->
            EdmsSwitchRow(
                title = stringResource(category.label()),
                checked = NotificationRules.categoryActive(prefs, permission, category),
                onCheckedChange = { onAction(NotificationsAction.SetCategory(category, it)) },
                enabled = pushOn,
            )
        }
        EdmsSwitchRow(
            title = stringResource(Res.string.notifications_web_sign_in),
            subtitle = stringResource(Res.string.notifications_web_sign_in_why),
            checked = true,
            onCheckedChange = {},
            enabled = false,
        )
        if (!pushOn) {
            Text(
                stringResource(Res.string.notifications_push_off_note),
                modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
                style = EdmsTheme.typography.label,
                color = EdmsTheme.colors.textMuted,
            )
        }
        SectionHeader(stringResource(Res.string.notifications_quiet), Modifier.padding(horizontal = EdmsTheme.spacing.lg))
        EdmsSwitchRow(
            title = stringResource(Res.string.notifications_quiet),
            subtitle = stringResource(Res.string.notifications_quiet_subtitle),
            checked = prefs.quietHours.enabled,
            onCheckedChange = { onAction(NotificationsAction.SetQuietHoursEnabled(it)) },
            enabled = pushOn,
        )
        if (prefs.quietHours.enabled && pushOn) {
            ListRow(
                title = stringResource(Res.string.notifications_start),
                meta = NotificationRules.format(prefs.quietHours.start),
                onClick = { picking = QuietTimePicker.Start },
            )
            ListRow(
                title = stringResource(Res.string.notifications_end),
                meta = NotificationRules.format(prefs.quietHours.end),
                subtitle = if (NotificationRules.runsOvernight(prefs.quietHours)) stringResource(Res.string.notifications_overnight) else null,
                onClick = { picking = QuietTimePicker.End },
            )
        }
    }
    picking?.let { which ->
        val current = if (which == QuietTimePicker.Start) prefs.quietHours.start else prefs.quietHours.end
        EdmsBottomSheet(
            onDismiss = { picking = null },
            title = stringResource(if (which == QuietTimePicker.Start) Res.string.notifications_start else Res.string.notifications_end),
        ) {
            Column(Modifier.selectableGroup()) {
                NotificationRules.QuietTimeOptions.forEach { time ->
                    EdmsRadioRow(NotificationRules.format(time), time == current, onClick = {
                        onAction(if (which == QuietTimePicker.Start) NotificationsAction.SetQuietStart(time) else NotificationsAction.SetQuietEnd(time))
                        picking = null
                    })
                }
            }
        }
    }
}

private enum class QuietTimePicker { Start, End }

private fun NotificationCategory.label(): StringResource = when (this) {
    NotificationCategory.APPROVALS -> Res.string.notifications_approvals
    NotificationCategory.MEMOS -> Res.string.notifications_memos
    NotificationCategory.LETTERS_AND_CIRCULARS -> Res.string.notifications_letters
    NotificationCategory.TASKS -> Res.string.notifications_tasks
    NotificationCategory.MENTIONS -> Res.string.notifications_mentions
}

@Preview
@Composable
private fun NotificationsLightPreview() = EdmsTheme(darkTheme = false) {
    NotificationsScreen(
        NotificationsUiState(LoadState.Content(previewNotificationPreferences)),
        NotificationPermissionStatus.Granted,
        {}, {}, {}, {},
        remember { SnackbarHostState() },
    )
}

@Preview
@Composable
private fun NotificationsDarkPreview() = EdmsTheme(darkTheme = true) {
    NotificationsScreen(
        NotificationsUiState(LoadState.Content(previewNotificationPreferences)),
        NotificationPermissionStatus.Granted,
        {}, {}, {}, {},
        remember { SnackbarHostState() },
    )
}
