package com.edmsplus.mobile.feature.settings.applock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsSwitchRow
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.settings.resources.Res
import com.edmsplus.mobile.feature.settings.resources.app_lock_explain
import com.edmsplus.mobile.feature.settings.resources.app_lock_no_enrolment
import com.edmsplus.mobile.feature.settings.resources.app_lock_no_lock
import com.edmsplus.mobile.feature.settings.resources.app_lock_switch
import com.edmsplus.mobile.feature.settings.resources.app_lock_switch_subtitle
import com.edmsplus.mobile.feature.settings.resources.app_lock_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun AppLockScreen(
    state: AppLockUiState,
    onToggle: (Boolean) -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(stringResource(Res.string.app_lock_title), onBack = onBack) },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            state.blocked?.let { reason ->
                InfoBanner(
                    text = stringResource(
                        if (reason == LockBlocked.NotEnrolled) Res.string.app_lock_no_enrolment else Res.string.app_lock_no_lock,
                    ),
                    tone = Tone.Warning,
                    modifier = Modifier.padding(EdmsTheme.spacing.lg),
                )
            }
            EdmsSwitchRow(
                title = stringResource(Res.string.app_lock_switch),
                subtitle = stringResource(Res.string.app_lock_switch_subtitle),
                checked = state.enabled,
                onCheckedChange = onToggle,
                icon = EdmsIcons.Fingerprint,
                // Turning it off stays possible when the phone cannot check, so nobody is stuck with the lock.
                enabled = !state.checking && (state.blocked == null || state.enabled),
            )
            Text(
                stringResource(Res.string.app_lock_explain),
                modifier = Modifier.padding(EdmsTheme.spacing.lg),
                style = EdmsTheme.typography.bodySmall,
                color = EdmsTheme.colors.textMuted,
            )
        }
    }
}

@Preview
@Composable
private fun AppLockLightPreview() = EdmsTheme(darkTheme = false) {
    AppLockScreen(AppLockUiState(enabled = true), {}, {}, remember { SnackbarHostState() })
}

@Preview
@Composable
private fun AppLockDarkPreview() = EdmsTheme(darkTheme = true) {
    AppLockScreen(AppLockUiState(enabled = true), {}, {}, remember { SnackbarHostState() })
}
