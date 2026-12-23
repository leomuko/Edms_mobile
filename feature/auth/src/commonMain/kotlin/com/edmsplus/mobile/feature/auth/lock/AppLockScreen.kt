package com.edmsplus.mobile.feature.auth.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsWordmark
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_lock_message
import com.edmsplus.mobile.feature.auth.resources.auth_lock_sign_in_with_password
import com.edmsplus.mobile.feature.auth.resources.auth_lock_title
import com.edmsplus.mobile.feature.auth.resources.auth_unlock
import com.edmsplus.mobile.feature.auth.resources.auth_unlock_failed
import com.edmsplus.mobile.feature.auth.resources.auth_unlock_locked_out
import com.edmsplus.mobile.feature.auth.resources.auth_unlock_unavailable
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun AppLockScreen(state: AppLockUiState, onAction: (AppLockAction) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md, Alignment.CenterVertically),
        ) {
            EdmsWordmark(height = 36.dp)
            IconTile(EdmsIcons.Fingerprint, tone = Tone.Info, size = 72.dp)
            Text(
                stringResource(Res.string.auth_lock_title),
                style = EdmsTheme.typography.title,
                color = EdmsTheme.colors.text,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(Res.string.auth_lock_message),
                style = EdmsTheme.typography.body,
                color = EdmsTheme.colors.textMuted,
                textAlign = TextAlign.Center,
            )
            state.problem?.let { problem ->
                InfoBanner(
                    stringResource(
                        when (problem) {
                            LockProblem.Failed -> Res.string.auth_unlock_failed
                            LockProblem.LockedOut -> Res.string.auth_unlock_locked_out
                            LockProblem.Unavailable -> Res.string.auth_unlock_unavailable
                        },
                    ),
                    tone = Tone.Danger,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            EdmsButton(
                text = stringResource(Res.string.auth_unlock),
                onClick = { onAction(AppLockAction.Unlock) },
                modifier = Modifier.fillMaxWidth(),
                enabled = state.problem != LockProblem.Unavailable,
                loading = state.authenticating,
            )
            EdmsButton(
                text = stringResource(Res.string.auth_lock_sign_in_with_password),
                onClick = { onAction(AppLockAction.SignInWithPassword) },
                modifier = Modifier.fillMaxWidth(),
                style = ButtonStyle.Text,
                enabled = !state.signingOut,
            )
        }
    }
}

@Preview
@Composable
private fun AppLockPreview() = EdmsTheme {
    AppLockScreen(AppLockUiState(problem = LockProblem.Failed), {})
}
