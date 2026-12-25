package com.edmsplus.mobile.feature.settings.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.navigation.AppLockSettings
import com.edmsplus.mobile.core.navigation.Appearance
import com.edmsplus.mobile.core.navigation.Assistant
import com.edmsplus.mobile.core.navigation.Calendar
import com.edmsplus.mobile.core.navigation.Conversations
import com.edmsplus.mobile.core.navigation.DemoControls
import com.edmsplus.mobile.core.navigation.Meetings
import com.edmsplus.mobile.core.navigation.NotificationPreferences
import com.edmsplus.mobile.core.navigation.OutOfOffice
import com.edmsplus.mobile.core.navigation.Profile
import com.edmsplus.mobile.core.navigation.RecycleBin
import com.edmsplus.mobile.core.navigation.SelectWorkspace
import com.edmsplus.mobile.core.navigation.Teams
import com.edmsplus.mobile.core.navigation.WebSignInOverview
import com.edmsplus.mobile.feature.settings.previewMoreState
import com.edmsplus.mobile.feature.settings.resources.Res
import com.edmsplus.mobile.feature.settings.resources.more_about
import com.edmsplus.mobile.feature.settings.resources.more_app
import com.edmsplus.mobile.feature.settings.resources.more_app_lock
import com.edmsplus.mobile.feature.settings.resources.more_appearance
import com.edmsplus.mobile.feature.settings.resources.more_assistant
import com.edmsplus.mobile.feature.settings.resources.more_calendar
import com.edmsplus.mobile.feature.settings.resources.more_demo_controls
import com.edmsplus.mobile.feature.settings.resources.more_help
import com.edmsplus.mobile.feature.settings.resources.more_meetings
import com.edmsplus.mobile.feature.settings.resources.more_messages
import com.edmsplus.mobile.feature.settings.resources.more_notifications
import com.edmsplus.mobile.feature.settings.resources.more_off
import com.edmsplus.mobile.feature.settings.resources.more_on
import com.edmsplus.mobile.feature.settings.resources.more_open_web
import com.edmsplus.mobile.feature.settings.resources.more_out_of_office
import com.edmsplus.mobile.feature.settings.resources.more_profile_open
import com.edmsplus.mobile.feature.settings.resources.more_recycle_bin
import com.edmsplus.mobile.feature.settings.resources.more_security
import com.edmsplus.mobile.feature.settings.resources.more_sign_out
import com.edmsplus.mobile.feature.settings.resources.more_sign_out_confirm
import com.edmsplus.mobile.feature.settings.resources.more_sign_out_message
import com.edmsplus.mobile.feature.settings.resources.more_sign_out_title
import com.edmsplus.mobile.feature.settings.resources.more_switch_workspace
import com.edmsplus.mobile.feature.settings.resources.more_teams
import com.edmsplus.mobile.feature.settings.resources.more_title
import com.edmsplus.mobile.feature.settings.resources.more_tools
import com.edmsplus.mobile.feature.settings.resources.more_version
import com.edmsplus.mobile.feature.settings.resources.more_web_sign_in
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun MoreScreen(
    state: MoreUiState,
    onAction: (MoreAction) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    EdmsScaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = { EdmsTopBar(stringResource(Res.string.more_title)) },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            ProfileCard(state) { onAction(MoreAction.Open(Profile)) }
            Group(Res.string.more_tools) {
                MoreRow(Res.string.more_messages, EdmsIcons.MessageCircle) { onAction(MoreAction.Open(Conversations)) }
                MoreRow(Res.string.more_calendar, EdmsIcons.CalendarDays) { onAction(MoreAction.Open(Calendar)) }
                MoreRow(Res.string.more_meetings, EdmsIcons.Video) { onAction(MoreAction.Open(Meetings)) }
                MoreRow(Res.string.more_teams, EdmsIcons.Users) { onAction(MoreAction.Open(Teams)) }
                MoreRow(Res.string.more_out_of_office, EdmsIcons.Plane) { onAction(MoreAction.Open(OutOfOffice)) }
                MoreRow(Res.string.more_recycle_bin, EdmsIcons.Trash) { onAction(MoreAction.Open(RecycleBin)) }
                MoreRow(Res.string.more_assistant, EdmsIcons.Sparkles) { onAction(MoreAction.Open(Assistant)) }
            }
            Group(Res.string.more_security) {
                MoreRow(Res.string.more_web_sign_in, EdmsIcons.ShieldCheck, status = state.webSignInOn) {
                    onAction(MoreAction.Open(WebSignInOverview))
                }
            }
            Group(Res.string.more_app) {
                MoreRow(Res.string.more_notifications, EdmsIcons.Bell) { onAction(MoreAction.Open(NotificationPreferences)) }
                MoreRow(Res.string.more_appearance, EdmsIcons.Palette) { onAction(MoreAction.Open(Appearance)) }
                MoreRow(Res.string.more_app_lock, EdmsIcons.Fingerprint, status = state.appLockOn) {
                    onAction(MoreAction.Open(AppLockSettings))
                }
                MoreRow(Res.string.more_switch_workspace, EdmsIcons.Repeat) { onAction(MoreAction.Open(SelectWorkspace(fromSettings = true))) }
            }
            Group(Res.string.more_about) {
                MoreRow(Res.string.more_help, EdmsIcons.CircleHelp) { onAction(MoreAction.OpenHelp) }
                MoreRow(Res.string.more_open_web, EdmsIcons.ExternalLink) { onAction(MoreAction.OpenWeb) }
                ListRow(
                    title = stringResource(Res.string.more_version),
                    meta = state.versionName,
                    leading = { IconTile(EdmsIcons.Info, tone = Tone.Neutral) },
                )
            }
            if (state.isDemo) {
                Group(null) {
                    MoreRow(Res.string.more_demo_controls, EdmsIcons.SlidersHorizontal) { onAction(MoreAction.Open(DemoControls)) }
                }
            }
            Group(null) {
                ListRow(
                    title = stringResource(Res.string.more_sign_out),
                    leading = { IconTile(EdmsIcons.LogOut, tone = Tone.Danger) },
                    onClick = { onAction(MoreAction.AskSignOut) },
                )
            }
            Spacer(Modifier.height(EdmsTheme.spacing.xl))
        }
    }
    if (state.confirmingSignOut) {
        ConfirmDialog(
            title = stringResource(Res.string.more_sign_out_title),
            message = stringResource(Res.string.more_sign_out_message, state.workspaceName),
            confirmLabel = stringResource(Res.string.more_sign_out_confirm),
            onConfirm = { onAction(MoreAction.ConfirmSignOut) },
            onDismiss = { onAction(MoreAction.CancelSignOut) },
            destructive = true,
        )
    }
}

@Composable
private fun ProfileCard(state: MoreUiState, onClick: () -> Unit) {
    EdmsCard(modifier = Modifier.padding(EdmsTheme.spacing.lg), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
            Avatar(state.name.ifEmpty { " " }, size = 56.dp, colorKey = state.avatarKey)
            Column(Modifier.weight(1f)) {
                Text(
                    state.name,
                    style = EdmsTheme.typography.subheading,
                    color = EdmsTheme.colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(state.jobTitle, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.workspaceName, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(EdmsIcons.ChevronRight, contentDescription = stringResource(Res.string.more_profile_open), tint = EdmsTheme.colors.textMuted)
        }
    }
}

@Composable
private fun Group(title: StringResource?, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (title != null) SectionHeader(stringResource(title), Modifier.padding(horizontal = EdmsTheme.spacing.lg))
        else Spacer(Modifier.height(EdmsTheme.spacing.sm))
        content()
        EdmsDivider()
    }
}

@Composable
private fun MoreRow(title: StringResource, icon: ImageVector, status: Boolean? = null, onClick: () -> Unit) {
    ListRow(
        title = stringResource(title),
        leading = { IconTile(icon, tone = Tone.Info) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                if (status != null) {
                    StatusPill(
                        stringResource(if (status) Res.string.more_on else Res.string.more_off),
                        tone = if (status) Tone.Success else Tone.Neutral,
                    )
                }
                Icon(EdmsIcons.ChevronRight, contentDescription = null, tint = EdmsTheme.colors.textMuted)
            }
        },
        onClick = onClick,
    )
}

@Preview
@Composable
private fun MoreLightPreview() = EdmsTheme(darkTheme = false) {
    MoreScreen(previewMoreState, {}, remember { SnackbarHostState() })
}

@Preview
@Composable
private fun MoreDarkPreview() = EdmsTheme(darkTheme = true) {
    MoreScreen(previewMoreState, {}, remember { SnackbarHostState() })
}
