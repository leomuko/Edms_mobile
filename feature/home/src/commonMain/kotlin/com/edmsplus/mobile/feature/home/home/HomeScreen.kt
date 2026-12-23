package com.edmsplus.mobile.feature.home.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.EdmsPullToRefresh
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.HomeTopBar
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.feature.home.home.components.CountersRow
import com.edmsplus.mobile.feature.home.home.components.GreetingHeader
import com.edmsplus.mobile.feature.home.home.components.NeedsActionSection
import com.edmsplus.mobile.feature.home.home.components.QuickActionsSection
import com.edmsplus.mobile.feature.home.home.components.RecentFilesSection
import com.edmsplus.mobile.feature.home.home.components.TodaysTasksSection
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_review
import com.edmsplus.mobile.feature.home.resources.home_web_sign_in_message
import com.edmsplus.mobile.feature.home.resources.home_web_sign_in_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun HomeScreen(
    state: HomeUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (HomeAction) -> Unit,
) {
    EdmsScaffold(
        topBar = {
            HomeTopBar(
                userName = state.fullName,
                unreadNotifications = state.unreadNotifications,
                onNotificationsClick = { onAction(HomeAction.OpenNotifications) },
                onAvatarClick = { onAction(HomeAction.OpenProfile) },
                avatarColorKey = state.avatarColorKey,
            )
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
        // The shell's tab bar already consumes the bottom inset.
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        EdmsPullToRefresh(
            isRefreshing = state.refreshing,
            onRefresh = { onAction(HomeAction.Refresh) },
            modifier = Modifier.padding(padding),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
            ) {
                item(key = "greeting") { GreetingHeader(state) }
                state.webSignIn?.let { request ->
                    item(key = "web-sign-in") {
                        InfoBanner(
                            title = stringResource(Res.string.home_web_sign_in_title),
                            text = stringResource(Res.string.home_web_sign_in_message, request.browser, request.os),
                            tone = Tone.Warning,
                            actionLabel = stringResource(Res.string.home_review),
                            onAction = { onAction(HomeAction.OpenWebSignIn(request)) },
                        )
                    }
                }
                item(key = "needs-action") {
                    NeedsActionSection(
                        state = state.needsAction,
                        now = state.now,
                        zone = state.zone,
                        onRetry = { onAction(HomeAction.Retry(HomeSection.NeedsAction)) },
                        onSeeAll = { onAction(HomeAction.SeeAllNeedsAction) },
                        onOpen = { onAction(HomeAction.OpenNeedsAction(it)) },
                    )
                }
                // One failure message for both is already shown above.
                if (state.summaryError == null) {
                    item(key = "counters") {
                        CountersRow(
                            state = state.counters,
                            onRetry = { onAction(HomeAction.Retry(HomeSection.Counters)) },
                            onOpen = { onAction(HomeAction.OpenCounter(it)) },
                        )
                    }
                }
                item(key = "tasks") {
                    TodaysTasksSection(
                        state = state.tasks,
                        completing = state.completingTasks,
                        now = state.now,
                        zone = state.zone,
                        onRetry = { onAction(HomeAction.Retry(HomeSection.Tasks)) },
                        onOpen = { onAction(HomeAction.OpenTask(it)) },
                        onComplete = { onAction(HomeAction.CompleteTask(it)) },
                    )
                }
                item(key = "quick-actions") { QuickActionsSection(onClick = { onAction(HomeAction.QuickActionClicked(it)) }) }
                item(key = "recent-files") {
                    RecentFilesSection(
                        state = state.recentFiles,
                        onRetry = { onAction(HomeAction.Retry(HomeSection.RecentFiles)) },
                        onOpen = { onAction(HomeAction.OpenFile(it)) },
                        onSeeAll = { onAction(HomeAction.SeeAllFiles) },
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun HomeLoadingPreview() = EdmsTheme {
    HomeScreen(HomeUiState(firstName = "Amara", fullName = "Amara Okello", workspaceName = "Northwind Holdings"), SnackbarHostState(), {})
}
