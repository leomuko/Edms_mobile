package com.edmsplus.mobile.feature.auth.workspace.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsTextArea
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_error_generic
import com.edmsplus.mobile.feature.auth.resources.auth_error_join_already
import com.edmsplus.mobile.feature.auth.resources.auth_error_join_id_required
import com.edmsplus.mobile.feature.auth.resources.auth_error_join_member
import com.edmsplus.mobile.feature.auth.resources.auth_error_join_not_found
import com.edmsplus.mobile.feature.auth.resources.auth_join_id_helper
import com.edmsplus.mobile.feature.auth.resources.auth_join_id_label
import com.edmsplus.mobile.feature.auth.resources.auth_join_message_label
import com.edmsplus.mobile.feature.auth.resources.auth_join_message_placeholder
import com.edmsplus.mobile.feature.auth.resources.auth_send_request
import com.edmsplus.mobile.feature.auth.workspace.JoinError
import com.edmsplus.mobile.feature.auth.workspace.JoinState
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun JoinTab(
    state: JoinState,
    onIdChange: (String) -> Unit,
    onMessageChange: (String) -> Unit,
    onSend: () -> Unit,
    contentPadding: PaddingValues,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        EdmsTextField(
            value = state.organizationId,
            onValueChange = onIdChange,
            label = stringResource(Res.string.auth_join_id_label),
            helper = stringResource(Res.string.auth_join_id_helper),
            error = when (state.error) {
                null -> null
                JoinError.IdRequired -> stringResource(Res.string.auth_error_join_id_required)
                JoinError.NotFound -> stringResource(Res.string.auth_error_join_not_found)
                JoinError.AlreadyMember -> stringResource(Res.string.auth_error_join_member)
                JoinError.AlreadyRequested -> stringResource(Res.string.auth_error_join_already)
                JoinError.Generic -> stringResource(Res.string.auth_error_generic)
            },
            leadingIcon = EdmsIcons.Building,
            enabled = !state.submitting,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        )
        EdmsTextArea(
            value = state.message,
            onValueChange = onMessageChange,
            label = stringResource(Res.string.auth_join_message_label),
            placeholder = stringResource(Res.string.auth_join_message_placeholder),
            maxLength = MAX_MESSAGE,
            minLines = 3,
            enabled = !state.submitting,
        )
        EdmsButton(
            text = stringResource(Res.string.auth_send_request),
            onClick = onSend,
            modifier = Modifier.fillMaxWidth(),
            enabled = state.organizationId.isNotEmpty(),
            loading = state.submitting,
        )
    }
}

private const val MAX_MESSAGE = 300
