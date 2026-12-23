package com.edmsplus.mobile.feature.auth.checkemail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SnackbarHostState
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
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.navigation.CheckEmailReason
import com.edmsplus.mobile.feature.auth.components.AuthLayout
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_back_to_sign_in
import com.edmsplus.mobile.feature.auth.resources.auth_check_email_registration
import com.edmsplus.mobile.feature.auth.resources.auth_check_email_reset
import com.edmsplus.mobile.feature.auth.resources.auth_check_email_title
import com.edmsplus.mobile.feature.auth.resources.auth_resend
import com.edmsplus.mobile.feature.auth.resources.auth_resend_in
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun CheckEmailScreen(
    state: CheckEmailUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (CheckEmailAction) -> Unit,
) {
    AuthLayout(snackbarHostState = snackbarHostState) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
        ) {
            IconTile(EdmsIcons.Mail, tone = Tone.Info, size = 64.dp)
            Text(
                stringResource(Res.string.auth_check_email_title),
                style = EdmsTheme.typography.title,
                color = EdmsTheme.colors.text,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(
                    when (state.reason) {
                        CheckEmailReason.Registration -> Res.string.auth_check_email_registration
                        CheckEmailReason.PasswordReset -> Res.string.auth_check_email_reset
                    },
                    state.email,
                ),
                style = EdmsTheme.typography.body,
                color = EdmsTheme.colors.textMuted,
                textAlign = TextAlign.Center,
            )
        }
        EdmsButton(
            text = if (state.resendSeconds > 0) {
                stringResource(Res.string.auth_resend_in, state.resendSeconds)
            } else {
                stringResource(Res.string.auth_resend)
            },
            onClick = { onAction(CheckEmailAction.Resend) },
            modifier = Modifier.fillMaxWidth(),
            style = ButtonStyle.Secondary,
            enabled = state.canResend,
            loading = state.resending,
        )
        EdmsButton(
            text = stringResource(Res.string.auth_back_to_sign_in),
            onClick = { onAction(CheckEmailAction.BackToSignIn) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview
@Composable
private fun CheckEmailPreview() = EdmsTheme {
    CheckEmailScreen(
        CheckEmailUiState("amara@example.com", CheckEmailReason.Registration, resendSeconds = 18),
        SnackbarHostState(),
        {},
    )
}
