package com.edmsplus.mobile.feature.home.home.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.RowSkeleton
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_no_access
import com.edmsplus.mobile.feature.home.resources.home_retry
import org.jetbrains.compose.resources.stringResource

/**
 * Shows one Home section: a few skeleton rows while loading, a small inline error with Retry when this
 * section failed (the others stay usable), or [content].
 */
@Composable
internal fun <T> SectionContent(
    state: LoadState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    skeletonRows: Int = 2,
    content: @Composable (T) -> Unit,
) {
    when (state) {
        LoadState.Loading -> EdmsCard(modifier, contentPadding = PaddingValues(EdmsTheme.spacing.xs)) {
            repeat(skeletonRows) { RowSkeleton() }
        }
        is LoadState.Failed -> SectionError(state.error, onRetry, modifier)
        is LoadState.Content -> content(state.value)
    }
}

@Composable
private fun SectionError(error: DataError, onRetry: () -> Unit, modifier: Modifier) {
    if (error == DataError.Forbidden) {
        // Asking again cannot help, so there is no Retry.
        InfoBanner(
            text = stringResource(error.messageRes),
            modifier = modifier,
            tone = Tone.Warning,
            title = stringResource(Res.string.home_no_access),
            icon = EdmsIcons.Lock,
        )
        return
    }
    InfoBanner(
        text = stringResource(error.messageRes),
        modifier = modifier,
        tone = Tone.Danger,
        actionLabel = stringResource(Res.string.home_retry),
        onAction = onRetry,
    )
}
