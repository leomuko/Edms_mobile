package com.edmsplus.mobile.feature.auth

import androidx.compose.runtime.Composable
import com.edmsplus.mobile.core.domain.session.EmailRules
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_error_email_invalid
import com.edmsplus.mobile.feature.auth.resources.auth_error_email_required
import org.jetbrains.compose.resources.stringResource

/** Why an e-mail field is rejected. The text is resolved in the UI so state stays free of strings. */
internal enum class EmailError { Required, Invalid }

internal fun validateEmail(email: String): EmailError? = when {
    email.isBlank() -> EmailError.Required
    !EmailRules.isValid(email) -> EmailError.Invalid
    else -> null
}

@Composable
internal fun EmailError?.text(): String? = when (this) {
    null -> null
    EmailError.Required -> stringResource(Res.string.auth_error_email_required)
    EmailError.Invalid -> stringResource(Res.string.auth_error_email_invalid)
}
