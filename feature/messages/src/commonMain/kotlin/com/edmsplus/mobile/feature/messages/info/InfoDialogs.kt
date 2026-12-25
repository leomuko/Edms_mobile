package com.edmsplus.mobile.feature.messages.info

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.PersonPicker
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.messages.Conversation
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_add_confirm
import com.edmsplus.mobile.feature.messages.resources.msg_add_members
import com.edmsplus.mobile.feature.messages.resources.msg_cancel
import com.edmsplus.mobile.feature.messages.resources.msg_error_name
import com.edmsplus.mobile.feature.messages.resources.msg_group_name
import com.edmsplus.mobile.feature.messages.resources.msg_leave_body
import com.edmsplus.mobile.feature.messages.resources.msg_leave_confirm
import com.edmsplus.mobile.feature.messages.resources.msg_leave_title
import com.edmsplus.mobile.feature.messages.resources.msg_remove
import com.edmsplus.mobile.feature.messages.resources.msg_remove_body
import com.edmsplus.mobile.feature.messages.resources.msg_remove_title
import com.edmsplus.mobile.feature.messages.resources.msg_rename
import com.edmsplus.mobile.feature.messages.resources.msg_rename_confirm
import org.jetbrains.compose.resources.stringResource

private const val GROUP_NAME_MAX = 60
private val PickerHeight = 360.dp

@Composable
internal fun InfoDialogs(
    conversation: Conversation,
    state: ConversationInfoUiState,
    onAction: (ConversationInfoAction) -> Unit,
) {
    val dismiss = { onAction(ConversationInfoAction.DismissDialog) }
    when (val dialog = state.dialog) {
        InfoDialog.None -> Unit
        is InfoDialog.Rename -> RenameSheet(dialog, onAction)
        is InfoDialog.AddMembers -> AddMembersSheet(dialog, state, onAction)
        is InfoDialog.ConfirmRemove -> ConfirmDialog(
            title = stringResource(Res.string.msg_remove_title, dialog.person.name),
            message = stringResource(Res.string.msg_remove_body, dialog.person.name, conversation.title),
            confirmLabel = stringResource(Res.string.msg_remove),
            onConfirm = { onAction(ConversationInfoAction.ConfirmRemove) },
            onDismiss = dismiss,
            dismissLabel = stringResource(Res.string.msg_cancel),
            destructive = true,
        )
        InfoDialog.ConfirmLeave -> ConfirmDialog(
            title = stringResource(Res.string.msg_leave_title, conversation.title),
            message = stringResource(Res.string.msg_leave_body),
            confirmLabel = stringResource(Res.string.msg_leave_confirm),
            onConfirm = { onAction(ConversationInfoAction.ConfirmLeave) },
            onDismiss = dismiss,
            dismissLabel = stringResource(Res.string.msg_cancel),
            destructive = true,
        )
    }
}

@Composable
private fun RenameSheet(dialog: InfoDialog.Rename, onAction: (ConversationInfoAction) -> Unit) {
    EdmsBottomSheet(
        onDismiss = { onAction(ConversationInfoAction.DismissDialog) },
        title = stringResource(Res.string.msg_rename),
    ) {
        EdmsTextField(
            value = dialog.name,
            onValueChange = { onAction(ConversationInfoAction.RenameChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(Res.string.msg_group_name),
            error = if (dialog.showError && dialog.name.isBlank()) stringResource(Res.string.msg_error_name) else null,
            maxLength = GROUP_NAME_MAX,
        )
        EdmsButton(
            stringResource(Res.string.msg_rename_confirm),
            onClick = { onAction(ConversationInfoAction.ConfirmRename) },
            modifier = Modifier.fillMaxWidth().padding(vertical = EdmsTheme.spacing.md),
        )
    }
}

@Composable
private fun AddMembersSheet(
    dialog: InfoDialog.AddMembers,
    state: ConversationInfoUiState,
    onAction: (ConversationInfoAction) -> Unit,
) {
    EdmsBottomSheet(
        onDismiss = { onAction(ConversationInfoAction.DismissDialog) },
        title = stringResource(Res.string.msg_add_members),
        scrollable = false,
    ) {
        StateHost(
            state = state.addable,
            onRetry = { onAction(ConversationInfoAction.RetryPeople) },
            modifier = Modifier.weight(1f, fill = false).height(PickerHeight),
        ) { people ->
            PersonPicker(
                people = people.map { it.toUi() },
                selectedIds = dialog.selected.map { it.value.toString() }.toSet(),
                onSelectionChange = { ids ->
                    onAction(ConversationInfoAction.AddSelectionChanged(ids.map { UserNo(it.toLong()) }.toSet()))
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        EdmsButton(
            stringResource(Res.string.msg_add_confirm),
            onClick = { onAction(ConversationInfoAction.ConfirmAddMembers) },
            modifier = Modifier.fillMaxWidth().padding(vertical = EdmsTheme.spacing.md),
            enabled = dialog.selected.isNotEmpty(),
        )
    }
}
