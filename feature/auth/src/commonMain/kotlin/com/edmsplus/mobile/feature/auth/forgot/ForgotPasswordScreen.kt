package com.edmsplus.mobile.feature.auth.forgot

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.auth.components.AuthLayout
import com.edmsplus.mobile.feature.auth.components.ScreenHeading
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_email
import com.edmsplus.mobile.feature.auth.resources.auth_error_generic
import com.edmsplus.mobile.feature.auth.resources.auth_forgot_message
import com.edmsplus.mobile.feature.auth.resources.auth_forgot_title
import com.edmsplus.mobile.feature.auth.resources.auth_send_reset_link
import com.edmsplus.mobile.feature.auth.text
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun ForgotPasswordScreen(state: ForgotPasswordUiState, onAction: (ForgotPasswordAction) -> Unit) {
    AuthLayout(
        topBar = { EdmsTopBar(title = stringResource(Res.string.auth_forgot_title), onBack = { onAction(ForgotPasswordAction.Back) }) },
    ) {
        ScreenHeading(
            title = stringResource(Res.string.auth_forgot_title),
            message = stringResource(Res.string.auth_forgot_message),
        )
        if (state.failed) InfoBanner(stringResource(Res.string.auth_error_generic), tone = Tone.Danger)
        EdmsTextField(
            value = state.email,
            onValueChange = { onAction(ForgotPasswordAction.EmailChanged(it)) },
            label = stringResource(Res.string.auth_email),
            error = state.emailError.text(),
            leadingIcon = EdmsIcons.Mail,
            enabled = !state.submitting,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onAction(ForgotPasswordAction.Submit) }),
        )
        EdmsButton(
            text = stringResource(Res.string.auth_send_reset_link),
            onClick = { onAction(ForgotPasswordAction.Submit) },
            modifier = Modifier.fillMaxWidth(),
            loading = state.submitting,
        )
    }
}

@Preview
@Composable
private fun ForgotPasswordPreview() = EdmsTheme {
    ForgotPasswordScreen(ForgotPasswordUiState(email = "amara@"), {})
}
