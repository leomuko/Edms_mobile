package com.edmsplus.mobile.feature.auth.workspace.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_create_organization
import com.edmsplus.mobile.feature.auth.resources.auth_create_organization_action
import com.edmsplus.mobile.feature.auth.resources.auth_error_name_long
import com.edmsplus.mobile.feature.auth.resources.auth_error_name_short
import com.edmsplus.mobile.feature.auth.resources.auth_error_organization_name_required
import com.edmsplus.mobile.feature.auth.resources.auth_organization_name
import com.edmsplus.mobile.feature.auth.workspace.CreateOrganizationState
import com.edmsplus.mobile.feature.auth.workspace.NameError
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CreateOrganizationSheet(
    state: CreateOrganizationState,
    onNameChange: (String) -> Unit,
    onCreate: () -> Unit,
    onDismiss: () -> Unit,
) {
    EdmsBottomSheet(onDismiss = onDismiss, title = stringResource(Res.string.auth_create_organization)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
        ) {
            EdmsTextField(
                value = state.name,
                onValueChange = onNameChange,
                label = stringResource(Res.string.auth_organization_name),
                error = when (state.error) {
                    null -> null
                    NameError.Required -> stringResource(Res.string.auth_error_organization_name_required)
                    NameError.TooShort -> stringResource(Res.string.auth_error_name_short)
                    NameError.TooLong -> stringResource(Res.string.auth_error_name_long)
                },
                enabled = !state.submitting,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onCreate() }),
            )
            EdmsButton(
                text = stringResource(Res.string.auth_create_organization_action),
                onClick = onCreate,
                modifier = Modifier.fillMaxWidth(),
                loading = state.submitting,
            )
        }
    }
}
