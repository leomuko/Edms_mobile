package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.edmsplus.mobile.core.designsystem.EdmsTheme

/**
 * Snackbar host in the EDMS+ style. Confirm actions in plain past tense ("Memo acknowledged") and offer Undo
 * with `hostState.showSnackbar(message, actionLabel = "Undo")`.
 */
@Composable
fun EdmsSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val colors = EdmsTheme.colors
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = EdmsTheme.shapes.medium,
            containerColor = colors.text,
            contentColor = colors.background,
            // The bar is inverted, so the action needs the inverse of the primary tone to stay at 4.5:1.
            actionColor = if (colors.isDark) Color(0xFF1D4ED8) else Color(0xFF9DBCFF),
        )
    }
}

/** Pull to refresh with the primary-coloured indicator. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EdmsPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = EdmsTheme.colors.surface,
                color = EdmsTheme.colors.primary,
            )
        },
        content = content,
    )
}
