package com.edmsplus.mobile.feature.auth.register

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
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
import com.edmsplus.mobile.feature.auth.resources.auth_confirm_password
import com.edmsplus.mobile.feature.auth.resources.auth_create_account
import com.edmsplus.mobile.feature.auth.resources.auth_email
import com.edmsplus.mobile.feature.auth.resources.auth_error_confirm_mismatch
import com.edmsplus.mobile.feature.auth.resources.auth_error_confirm_required
import com.edmsplus.mobile.feature.auth.resources.auth_error_generic
import com.edmsplus.mobile.feature.auth.resources.auth_error_name_required
import com.edmsplus.mobile.feature.auth.resources.auth_error_password_rules
import com.edmsplus.mobile.feature.auth.resources.auth_full_name
import com.edmsplus.mobile.feature.auth.resources.auth_password
import com.edmsplus.mobile.feature.auth.resources.auth_register_message
import com.edmsplus.mobile.feature.auth.resources.auth_register_title
import com.edmsplus.mobile.feature.auth.resources.auth_rule_length
import com.edmsplus.mobile.feature.auth.resources.auth_rule_letter
import com.edmsplus.mobile.feature.auth.resources.auth_rule_met
import com.edmsplus.mobile.feature.auth.resources.auth_rule_number
import com.edmsplus.mobile.feature.auth.resources.auth_rule_unmet
import com.edmsplus.mobile.feature.auth.resources.auth_title_create_account
import com.edmsplus.mobile.feature.auth.text
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun RegisterScreen(state: RegisterUiState, onAction: (RegisterAction) -> Unit) {
    val spacing = EdmsTheme.spacing
    AuthLayout(
        topBar = { EdmsTopBar(title = stringResource(Res.string.auth_title_create_account), onBack = { onAction(RegisterAction.BackToSignIn) }) },
    ) {
        ScreenHeading(
            title = stringResource(Res.string.auth_register_title),
            message = stringResource(Res.string.auth_register_message),
        )
        if (state.failed) InfoBanner(stringResource(Res.string.auth_error_generic), tone = Tone.Danger)
        Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
            EdmsTextField(
                value = state.fullName,
                onValueChange = { onAction(RegisterAction.NameChanged(it)) },
                label = stringResource(Res.string.auth_full_name),
                error = if (state.nameRequired) stringResource(Res.string.auth_error_name_required) else null,
                leadingIcon = EdmsIcons.User,
                enabled = !state.submitting,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            )
            EdmsTextField(
                value = state.email,
                onValueChange = { onAction(RegisterAction.EmailChanged(it)) },
                label = stringResource(Res.string.auth_email),
                error = state.emailError.text(),
                leadingIcon = EdmsIcons.Mail,
                enabled = !state.submitting,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
            EdmsTextField(
                value = state.password,
                onValueChange = { onAction(RegisterAction.PasswordChanged(it)) },
                label = stringResource(Res.string.auth_password),
                error = if (state.passwordRulesFailed) stringResource(Res.string.auth_error_password_rules) else null,
                leadingIcon = EdmsIcons.Lock,
                isPassword = true,
                enabled = !state.submitting,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            PasswordChecklist(state)
            EdmsTextField(
                value = state.confirm,
                onValueChange = { onAction(RegisterAction.ConfirmChanged(it)) },
                label = stringResource(Res.string.auth_confirm_password),
                error = when (state.confirmError) {
                    null -> null
                    ConfirmError.Required -> stringResource(Res.string.auth_error_confirm_required)
                    ConfirmError.Mismatch -> stringResource(Res.string.auth_error_confirm_mismatch)
                },
                leadingIcon = EdmsIcons.Lock,
                isPassword = true,
                enabled = !state.submitting,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAction(RegisterAction.Submit) }),
            )
        }
        EdmsButton(
            text = stringResource(Res.string.auth_create_account),
            onClick = { onAction(RegisterAction.Submit) },
            modifier = Modifier.fillMaxWidth(),
            loading = state.submitting,
        )
    }
}

@Composable
private fun PasswordChecklist(state: RegisterUiState) {
    val rules = state.rules
    Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
        RuleRow(stringResource(Res.string.auth_rule_length), rules.longEnough, state.passwordRulesFailed)
        RuleRow(stringResource(Res.string.auth_rule_number), rules.hasNumber, state.passwordRulesFailed)
        RuleRow(stringResource(Res.string.auth_rule_letter), rules.hasLetter, state.passwordRulesFailed)
    }
}

/** Colour is never the only signal: the icon and the spoken state change as well. */
@Composable
private fun RuleRow(text: String, met: Boolean, showFailure: Boolean) {
    val colors = EdmsTheme.colors
    val tint = when {
        met -> colors.success.content
        showFailure -> colors.danger.content
        else -> colors.textMuted
    }
    val state = stringResource(if (met) Res.string.auth_rule_met else Res.string.auth_rule_unmet)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
    ) {
        Icon(if (met) EdmsIcons.CircleCheck else EdmsIcons.Circle, contentDescription = state, tint = tint, modifier = Modifier.size(18.dp))
        Text(text, style = EdmsTheme.typography.bodySmall, color = tint)
    }
}

@Preview
@Composable
private fun RegisterPreview() = EdmsTheme {
    RegisterScreen(RegisterUiState(fullName = "Amara Okello", email = "amara@example.com", password = "abc"), {})
}
