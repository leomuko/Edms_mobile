package com.edmsplus.mobile.feature.auth.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCheckbox
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsWordmark
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.auth.components.AuthLayout
import com.edmsplus.mobile.feature.auth.components.ScreenHeading
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_create_account
import com.edmsplus.mobile.feature.auth.resources.auth_demo_banner
import com.edmsplus.mobile.feature.auth.resources.auth_email
import com.edmsplus.mobile.feature.auth.resources.auth_error_bad_credentials
import com.edmsplus.mobile.feature.auth.resources.auth_error_generic
import com.edmsplus.mobile.feature.auth.resources.auth_error_offline
import com.edmsplus.mobile.feature.auth.resources.auth_error_password_required
import com.edmsplus.mobile.feature.auth.resources.auth_forgot_password
import com.edmsplus.mobile.feature.auth.resources.auth_keep_signed_in
import com.edmsplus.mobile.feature.auth.resources.auth_new_here
import com.edmsplus.mobile.feature.auth.resources.auth_or
import com.edmsplus.mobile.feature.auth.resources.auth_password
import com.edmsplus.mobile.feature.auth.resources.auth_sign_in
import com.edmsplus.mobile.feature.auth.resources.auth_sign_in_google
import com.edmsplus.mobile.feature.auth.resources.auth_sign_in_microsoft
import com.edmsplus.mobile.feature.auth.resources.auth_terms
import com.edmsplus.mobile.feature.auth.resources.auth_welcome_back
import com.edmsplus.mobile.feature.auth.resources.auth_welcome_back_message
import com.edmsplus.mobile.feature.auth.text
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun SignInScreen(state: SignInUiState, onAction: (SignInAction) -> Unit) {
    val spacing = EdmsTheme.spacing
    AuthLayout {
        InfoBanner(text = stringResource(Res.string.auth_demo_banner), tone = Tone.Neutral)
        EdmsWordmark(Modifier.padding(top = spacing.sm))
        ScreenHeading(
            title = stringResource(Res.string.auth_welcome_back),
            message = stringResource(Res.string.auth_welcome_back_message),
        )
        state.problem?.let { problem ->
            InfoBanner(
                text = stringResource(
                    when (problem) {
                        SignInProblem.BadCredentials -> Res.string.auth_error_bad_credentials
                        SignInProblem.Offline -> Res.string.auth_error_offline
                        SignInProblem.Generic -> Res.string.auth_error_generic
                    },
                ),
                tone = Tone.Danger,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
            EdmsTextField(
                value = state.email,
                onValueChange = { onAction(SignInAction.EmailChanged(it)) },
                label = stringResource(Res.string.auth_email),
                error = state.emailError.text(),
                leadingIcon = EdmsIcons.Mail,
                enabled = !state.isBusy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
            EdmsTextField(
                value = state.password,
                onValueChange = { onAction(SignInAction.PasswordChanged(it)) },
                label = stringResource(Res.string.auth_password),
                error = if (state.passwordRequired) stringResource(Res.string.auth_error_password_required) else null,
                leadingIcon = EdmsIcons.Lock,
                isPassword = true,
                enabled = !state.isBusy,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAction(SignInAction.SignIn) }),
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EdmsCheckbox(
                    checked = state.keepSignedIn,
                    onCheckedChange = { onAction(SignInAction.KeepSignedInChanged(it)) },
                    label = stringResource(Res.string.auth_keep_signed_in),
                    modifier = Modifier.weight(1f),
                    enabled = !state.isBusy,
                )
                EdmsButton(
                    text = stringResource(Res.string.auth_forgot_password),
                    onClick = { onAction(SignInAction.ForgotPassword) },
                    style = ButtonStyle.Text,
                    enabled = !state.isBusy,
                )
            }
        }
        EdmsButton(
            text = stringResource(Res.string.auth_sign_in),
            onClick = { onAction(SignInAction.SignIn) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isBusy || state.busy == SignInBusy.Password,
            loading = state.busy == SignInBusy.Password,
        )
        OrDivider()
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            EdmsButton(
                text = stringResource(Res.string.auth_sign_in_google),
                onClick = { onAction(SignInAction.Google) },
                modifier = Modifier.fillMaxWidth(),
                style = ButtonStyle.Secondary,
                enabled = !state.isBusy || state.busy == SignInBusy.Google,
                loading = state.busy == SignInBusy.Google,
            )
            EdmsButton(
                text = stringResource(Res.string.auth_sign_in_microsoft),
                onClick = { onAction(SignInAction.Microsoft) },
                modifier = Modifier.fillMaxWidth(),
                style = ButtonStyle.Secondary,
                enabled = !state.isBusy || state.busy == SignInBusy.Microsoft,
                loading = state.busy == SignInBusy.Microsoft,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.auth_new_here),
                style = EdmsTheme.typography.body,
                color = EdmsTheme.colors.textMuted,
            )
            EdmsButton(
                text = stringResource(Res.string.auth_create_account),
                onClick = { onAction(SignInAction.CreateAccount) },
                style = ButtonStyle.Text,
                enabled = !state.isBusy,
            )
        }
        Text(
            stringResource(Res.string.auth_terms),
            style = EdmsTheme.typography.label,
            color = EdmsTheme.colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun OrDivider() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
        EdmsDivider(Modifier.weight(1f))
        Text(stringResource(Res.string.auth_or), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
        EdmsDivider(Modifier.weight(1f))
    }
}

@Preview
@Composable
private fun SignInPreview() = EdmsTheme {
    SignInScreen(SignInUiState(email = "amara@example.com", problem = SignInProblem.BadCredentials)) {}
}

@Preview
@Composable
private fun SignInBusyPreview() = EdmsTheme {
    SignInScreen(SignInUiState(email = "amara@example.com", password = "secret", busy = SignInBusy.Google)) {}
}
