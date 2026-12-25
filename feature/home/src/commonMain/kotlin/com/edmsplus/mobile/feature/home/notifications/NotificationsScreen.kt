package com.edmsplus.mobile.feature.home.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.DataErrorState
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.SegmentedTab
import com.edmsplus.mobile.core.designsystem.components.SegmentedTabs
import com.edmsplus.mobile.core.designsystem.components.SwipeToggleRow
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.notifications.Notification
import com.edmsplus.mobile.core.domain.notifications.NotificationKind
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_day_earlier
import com.edmsplus.mobile.feature.home.resources.home_day_today
import com.edmsplus.mobile.feature.home.resources.home_day_yesterday
import com.edmsplus.mobile.feature.home.resources.home_mark_all_read
import com.edmsplus.mobile.feature.home.resources.home_mark_read
import com.edmsplus.mobile.feature.home.resources.home_mark_unread
import com.edmsplus.mobile.feature.home.resources.home_notifications_empty
import com.edmsplus.mobile.feature.home.resources.home_notifications_empty_message
import com.edmsplus.mobile.feature.home.resources.home_notifications_title
import com.edmsplus.mobile.feature.home.resources.home_notifications_unread_empty
import com.edmsplus.mobile.feature.home.resources.home_notifications_unread_empty_message
import com.edmsplus.mobile.feature.home.resources.home_tab_all
import com.edmsplus.mobile.feature.home.resources.home_tab_unread
import com.edmsplus.mobile.feature.home.resources.home_unread
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun NotificationsScreen(
    state: NotificationsUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (NotificationsAction) -> Unit,
) {
    EdmsScaffold(
        topBar = {
            EdmsTopBar(
                title = stringResource(Res.string.home_notifications_title),
                onBack = { onAction(NotificationsAction.Back) },
                actions = {
                    EdmsButton(
                        text = stringResource(Res.string.home_mark_all_read),
                        onClick = { onAction(NotificationsAction.MarkAllRead) },
                        style = ButtonStyle.Text,
                        enabled = state.unreadCount > 0,
                    )
                },
            )
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SegmentedTabs(
                tabs = listOf(
                    SegmentedTab(stringResource(Res.string.home_tab_all)),
                    SegmentedTab(stringResource(Res.string.home_tab_unread), state.unreadCount),
                ),
                selectedIndex = state.tab.ordinal,
                onSelect = { onAction(NotificationsAction.SelectTab(NotificationTab.entries[it])) },
                modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm),
            )
            when (val loaded = state.notifications) {
                LoadState.Loading -> ListSkeleton()
                is LoadState.Failed -> DataErrorState(loaded.error, onRetry = { onAction(NotificationsAction.Retry) })
                is LoadState.Content -> {
                    val sections = state.sections
                    if (sections.isEmpty()) {
                        EmptyForTab(state.tab)
                    } else {
                        NotificationList(sections, onAction)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyForTab(tab: NotificationTab) {
    if (tab == NotificationTab.Unread) {
        EmptyState(
            title = stringResource(Res.string.home_notifications_unread_empty),
            message = stringResource(Res.string.home_notifications_unread_empty_message),
            icon = EdmsIcons.CheckCheck,
        )
    } else {
        EmptyState(
            title = stringResource(Res.string.home_notifications_empty),
            message = stringResource(Res.string.home_notifications_empty_message),
            icon = EdmsIcons.BellOff,
        )
    }
}

@Composable
private fun NotificationList(sections: List<NotificationSection>, onAction: (NotificationsAction) -> Unit) {
    val dates = remember { RelativeDateFormatter() }
    LazyColumn(contentPadding = PaddingValues(bottom = EdmsTheme.spacing.lg)) {
        sections.forEach { section ->
            item(key = "header-${section.group}") {
                SectionHeader(stringResource(section.group.labelRes()), Modifier.padding(horizontal = EdmsTheme.spacing.lg))
            }
            items(section.items, key = { it.id.value }) { notification ->
                NotificationRow(notification, dates.format(notification.at), onAction)
            }
        }
    }
}

@Composable
private fun NotificationRow(notification: Notification, time: String, onAction: (NotificationsAction) -> Unit) {
    val colors = EdmsTheme.colors
    SwipeToggleRow(
        actionLabel = stringResource(if (notification.read) Res.string.home_mark_unread else Res.string.home_mark_read),
        actionIcon = if (notification.read) EdmsIcons.Mail else EdmsIcons.MailOpen,
        onToggle = { onAction(NotificationsAction.ToggleRead(notification)) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .heightIn(min = 72.dp)
                .clickable(role = Role.Button) { onAction(NotificationsAction.Open(notification)) }
                .padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
            verticalAlignment = Alignment.Top,
        ) {
            IconTile(notification.kind.icon(), tone = notification.kind.tone())
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    notification.title,
                    style = EdmsTheme.typography.bodyStrong.copy(fontWeight = if (notification.read) FontWeight.Normal else FontWeight.SemiBold),
                    color = colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    notification.body,
                    style = EdmsTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(time, style = EdmsTheme.typography.label, color = colors.textMuted)
            }
            if (!notification.read) {
                val unread = stringResource(Res.string.home_unread)
                Box(
                    Modifier
                        .padding(top = EdmsTheme.spacing.sm)
                        .size(10.dp)
                        .background(colors.primary, CircleShape)
                        .semantics { contentDescription = unread },
                )
            }
        }
    }
}

private fun DayGroup.labelRes(): StringResource = when (this) {
    DayGroup.Today -> Res.string.home_day_today
    DayGroup.Yesterday -> Res.string.home_day_yesterday
    DayGroup.Earlier -> Res.string.home_day_earlier
}

private fun NotificationKind.icon(): ImageVector = when (this) {
    NotificationKind.APPROVAL -> EdmsIcons.ClipboardCheck
    NotificationKind.WORKFLOW_UPDATE -> EdmsIcons.Workflow
    NotificationKind.MEMO -> EdmsIcons.Mail
    NotificationKind.LETTER -> EdmsIcons.FileText
    NotificationKind.CIRCULAR -> EdmsIcons.Megaphone
    NotificationKind.TASK -> EdmsIcons.SquareCheck
    NotificationKind.MENTION -> EdmsIcons.AtSign
    NotificationKind.MEETING -> EdmsIcons.Calendar
    NotificationKind.WEB_SIGN_IN -> EdmsIcons.ShieldCheck
    NotificationKind.SYSTEM -> EdmsIcons.Info
}

private fun NotificationKind.tone(): Tone = when (this) {
    NotificationKind.APPROVAL, NotificationKind.WORKFLOW_UPDATE -> Tone.Info
    NotificationKind.WEB_SIGN_IN -> Tone.Warning
    NotificationKind.TASK -> Tone.Success
    else -> Tone.Neutral
}

@Preview
@Composable
private fun NotificationsLoadingPreview() = EdmsTheme {
    NotificationsScreen(NotificationsUiState(), SnackbarHostState(), {})
}
