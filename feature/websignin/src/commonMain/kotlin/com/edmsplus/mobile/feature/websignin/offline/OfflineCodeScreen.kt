package com.edmsplus.mobile.feature.websignin.offline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.CountdownRing
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.SkeletonBox
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.websignin.common.groupCode
import com.edmsplus.mobile.feature.websignin.common.spokenDigits
import com.edmsplus.mobile.feature.websignin.resources.Res
import com.edmsplus.mobile.feature.websignin.resources.websignin_offline_copy
import com.edmsplus.mobile.feature.websignin.resources.websignin_offline_intro
import com.edmsplus.mobile.feature.websignin.resources.websignin_offline_new_code
import com.edmsplus.mobile.feature.websignin.resources.websignin_offline_not_set_up
import com.edmsplus.mobile.feature.websignin.resources.websignin_offline_not_set_up_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_offline_refreshing
import com.edmsplus.mobile.feature.websignin.resources.websignin_offline_spoken
import com.edmsplus.mobile.feature.websignin.resources.websignin_offline_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_offline_unverified
import com.edmsplus.mobile.feature.websignin.resources.websignin_offline_warning
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun OfflineCodeScreen(
    state: OfflineCodeUiState,
    onAction: (OfflineCodeAction) -> Unit,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
) {
    val spacing = EdmsTheme.spacing
    EdmsScaffold(
        topBar = { EdmsTopBar(stringResource(Res.string.websignin_offline_title), onBack = onBack) },
        snackbarHost = { EdmsSnackbarHost(snackbar) },
        bottomBar = {
            if (state != OfflineCodeUiState.NotSetUp) BottomActionBar {
                EdmsButton(
                    stringResource(Res.string.websignin_offline_copy),
                    { onAction(OfflineCodeAction.Copy) },
                    Modifier.weight(1f),
                    enabled = state is OfflineCodeUiState.Showing,
                    leadingIcon = EdmsIcons.Copy,
                )
            }
        },
    ) { padding ->
        if (state == OfflineCodeUiState.NotSetUp) {
            EmptyState(
                stringResource(Res.string.websignin_offline_not_set_up),
                modifier = Modifier.padding(padding),
                message = stringResource(Res.string.websignin_offline_not_set_up_message),
                icon = EdmsIcons.KeyRound,
            )
        } else Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(Res.string.websignin_offline_intro), style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted)
            when (state) {
                OfflineCodeUiState.Loading, OfflineCodeUiState.Refreshing -> Refreshing()
                is OfflineCodeUiState.Showing -> Showing(state)
                OfflineCodeUiState.NotSetUp -> Unit
            }
            if (state is OfflineCodeUiState.Showing && state.unverified) {
                InfoBanner(text = stringResource(Res.string.websignin_offline_unverified))
            }
            InfoBanner(text = stringResource(Res.string.websignin_offline_warning))
        }
    }
}

@Composable
private fun Showing(state: OfflineCodeUiState.Showing) {
    // TalkBack reads digit by digit, and the countdown is part of the same announcement.
    val spoken = stringResource(Res.string.websignin_offline_spoken, spokenDigits(state.code)) + ", " +
        pluralStringResource(Res.plurals.websignin_offline_new_code, state.secondsLeft, state.secondsLeft)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
        CountdownRing(
            fraction = state.fraction,
            size = 240.dp,
            strokeWidth = 10.dp,
            modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
        ) {
            Text(groupCode(state.code), style = EdmsTheme.typography.numeral, color = EdmsTheme.colors.text)
        }
        Text(
            pluralStringResource(Res.plurals.websignin_offline_new_code, state.secondsLeft, state.secondsLeft),
            style = EdmsTheme.typography.bodySmall,
            color = EdmsTheme.colors.textMuted,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

@Composable
private fun Refreshing() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
        CountdownRing(fraction = 0f, size = 240.dp, strokeWidth = 10.dp) {
            SkeletonBox(Modifier.padding(horizontal = 56.dp).fillMaxWidth().padding(vertical = 12.dp))
        }
        Text(
            stringResource(Res.string.websignin_offline_refreshing),
            style = EdmsTheme.typography.bodySmall,
            color = EdmsTheme.colors.textMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview
@Composable
private fun OfflineCodeLightPreview() = EdmsTheme(darkTheme = false) {
    OfflineCodeScreen(OfflineCodeUiState.Showing("482913", secondsLeft = 18, fraction = 0.6f), {}, {}, remember { SnackbarHostState() })
}

@Preview
@Composable
private fun OfflineCodeDarkPreview() = EdmsTheme(darkTheme = true) {
    OfflineCodeScreen(OfflineCodeUiState.Showing("482913", secondsLeft = 18, fraction = 0.6f), {}, {}, remember { SnackbarHostState() })
}
