package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.resources.Res
import com.edmsplus.mobile.core.designsystem.resources.ds_conflict_message
import com.edmsplus.mobile.core.designsystem.resources.ds_conflict_title
import com.edmsplus.mobile.core.designsystem.resources.ds_empty_title
import com.edmsplus.mobile.core.designsystem.resources.ds_error_message
import com.edmsplus.mobile.core.designsystem.resources.ds_error_title
import com.edmsplus.mobile.core.designsystem.resources.ds_no_permission_message
import com.edmsplus.mobile.core.designsystem.resources.ds_no_permission_title
import com.edmsplus.mobile.core.designsystem.resources.ds_not_found_message
import com.edmsplus.mobile.core.designsystem.resources.ds_not_found_title
import com.edmsplus.mobile.core.designsystem.resources.ds_offline_message
import com.edmsplus.mobile.core.designsystem.resources.ds_offline_title
import com.edmsplus.mobile.core.designsystem.resources.ds_reload
import com.edmsplus.mobile.core.designsystem.resources.ds_retry
import com.edmsplus.mobile.core.designsystem.resources.ds_unauthorized_message
import com.edmsplus.mobile.core.designsystem.resources.ds_unauthorized_title
import org.jetbrains.compose.resources.stringResource

/** Centered message block shared by the empty, error and no-permission states. Scrolls so it survives 200% text. */
@Composable
private fun MessageState(
    icon: ImageVector,
    title: String,
    message: String?,
    tone: Tone,
    modifier: Modifier,
    actionLabel: String?,
    onAction: (() -> Unit)?,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Scrolls so the button stays reachable above a keyboard. Inside a list or another scrolling parent the
        // height is unlimited: that parent scrolls, and a second scroll here would crash.
        val scroll = if (constraints.hasBoundedHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier
        Column(
            modifier = scroll.padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconTile(icon, tone = tone, size = 64.dp)
            Box(Modifier.padding(top = 8.dp))
            Text(title, style = EdmsTheme.typography.heading, color = EdmsTheme.colors.text, textAlign = TextAlign.Center)
            if (message != null) {
                Text(message, style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted, textAlign = TextAlign.Center)
            }
            if (actionLabel != null && onAction != null) {
                Box(Modifier.padding(top = 8.dp))
                EdmsButton(actionLabel, onClick = onAction, style = ButtonStyle.Secondary)
            }
        }
    }
}

/** Nothing to show yet. Say what will appear here and, if useful, what to do. */
@Composable
fun EmptyState(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    icon: ImageVector = EdmsIcons.Inbox,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) = MessageState(icon, title, message, Tone.Neutral, modifier, actionLabel, onAction)

/** A failed load with a retry button. */
@Composable
fun ErrorState(
    modifier: Modifier = Modifier,
    title: String = stringResource(Res.string.ds_error_title),
    message: String? = stringResource(Res.string.ds_error_message),
    icon: ImageVector = EdmsIcons.CircleAlert,
    onRetry: (() -> Unit)? = null,
    retryLabel: String = stringResource(Res.string.ds_retry),
    tone: Tone = Tone.Danger,
) = MessageState(icon, title, message, tone, modifier, retryLabel.takeIf { onRetry != null }, onRetry)

/** The user is signed in but may not see this. No retry: asking again won't help. */
@Composable
fun NoPermissionState(
    modifier: Modifier = Modifier,
    message: String = stringResource(Res.string.ds_no_permission_message),
) = MessageState(EdmsIcons.Lock, stringResource(Res.string.ds_no_permission_title), message, Tone.Warning, modifier, null, null)

@Composable
fun OfflineState(modifier: Modifier = Modifier, onRetry: () -> Unit) = MessageState(
    EdmsIcons.WifiOff,
    stringResource(Res.string.ds_offline_title),
    stringResource(Res.string.ds_offline_message),
    Tone.Neutral,
    modifier,
    stringResource(Res.string.ds_retry),
    onRetry,
)

/** The error screen for any [DataError]: Forbidden gets the no-permission state, Offline the offline message. */
@Composable
fun DataErrorState(error: DataError, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    when (error) {
        DataError.Forbidden -> NoPermissionState(modifier)
        DataError.Offline -> OfflineState(modifier, onRetry)
        DataError.NotFound -> ErrorState(
            modifier,
            stringResource(Res.string.ds_not_found_title),
            stringResource(Res.string.ds_not_found_message),
            EdmsIcons.Search,
            onRetry,
            tone = Tone.Neutral,
        )
        DataError.Conflict -> ErrorState(
            modifier,
            stringResource(Res.string.ds_conflict_title),
            stringResource(Res.string.ds_conflict_message),
            EdmsIcons.RefreshCw,
            onRetry,
            stringResource(Res.string.ds_reload),
            Tone.Warning,
        )
        DataError.Unauthorized -> ErrorState(
            modifier,
            stringResource(Res.string.ds_unauthorized_title),
            stringResource(Res.string.ds_unauthorized_message),
            EdmsIcons.LockOpen,
            onRetry,
            tone = Tone.Warning,
        )
        is DataError.Validation, is DataError.Unknown -> ErrorState(modifier, onRetry = onRetry)
    }
}

/**
 * Maps a [LoadState] to a skeleton, the content, an empty state, or the right error screen.
 * [emptyWhen] decides when loaded content counts as empty (for example `{ it.isEmpty() }`).
 */
@Composable
fun <T> StateHost(
    state: LoadState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    skeleton: @Composable () -> Unit = { ListSkeleton() },
    emptyWhen: (T) -> Boolean = { false },
    empty: @Composable () -> Unit = { EmptyState(title = stringResource(Res.string.ds_empty_title)) },
    content: @Composable (T) -> Unit,
) {
    Box(modifier = modifier) {
        when (state) {
            LoadState.Loading -> skeleton()
            is LoadState.Failed -> DataErrorState(state.error, onRetry)
            is LoadState.Content -> if (emptyWhen(state.value)) empty() else content(state.value)
        }
    }
}
