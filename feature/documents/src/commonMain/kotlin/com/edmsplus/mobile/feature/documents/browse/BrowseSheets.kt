package com.edmsplus.mobile.feature.documents.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsRadioRow
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.LabelValue
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.documents.Folder
import com.edmsplus.mobile.core.domain.documents.SortBy
import com.edmsplus.mobile.core.domain.documents.SortDirection
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_add
import com.edmsplus.mobile.feature.documents.resources.docs_add_new_folder
import com.edmsplus.mobile.feature.documents.resources.docs_add_scan
import com.edmsplus.mobile.feature.documents.resources.docs_add_upload_files
import com.edmsplus.mobile.feature.documents.resources.docs_add_upload_photos
import com.edmsplus.mobile.feature.documents.resources.docs_cancel
import com.edmsplus.mobile.feature.documents.resources.docs_create
import com.edmsplus.mobile.feature.documents.resources.docs_delete_confirm
import com.edmsplus.mobile.feature.documents.resources.docs_delete_message
import com.edmsplus.mobile.feature.documents.resources.docs_delete_title
import com.edmsplus.mobile.feature.documents.resources.docs_details_access
import com.edmsplus.mobile.feature.documents.resources.docs_details_items
import com.edmsplus.mobile.feature.documents.resources.docs_details_modified
import com.edmsplus.mobile.feature.documents.resources.docs_details_modified_by
import com.edmsplus.mobile.feature.documents.resources.docs_details_title
import com.edmsplus.mobile.feature.documents.resources.docs_items_count
import com.edmsplus.mobile.feature.documents.resources.docs_move_blocked_message
import com.edmsplus.mobile.feature.documents.resources.docs_move_blocked_title
import com.edmsplus.mobile.feature.documents.resources.docs_name_hint
import com.edmsplus.mobile.feature.documents.resources.docs_name_label
import com.edmsplus.mobile.feature.documents.resources.docs_new_folder_title
import com.edmsplus.mobile.feature.documents.resources.docs_ok
import com.edmsplus.mobile.feature.documents.resources.docs_rename_save
import com.edmsplus.mobile.feature.documents.resources.docs_rename_title
import com.edmsplus.mobile.feature.documents.resources.docs_sort
import com.edmsplus.mobile.feature.documents.resources.docs_sort_ascending
import com.edmsplus.mobile.feature.documents.resources.docs_sort_date
import com.edmsplus.mobile.feature.documents.resources.docs_sort_descending
import com.edmsplus.mobile.feature.documents.resources.docs_sort_direction
import com.edmsplus.mobile.feature.documents.resources.docs_sort_name
import com.edmsplus.mobile.feature.documents.resources.docs_sort_size
import com.edmsplus.mobile.feature.documents.support.extensionLabel
import com.edmsplus.mobile.feature.documents.support.label
import com.edmsplus.mobile.feature.documents.support.message
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun BrowseDialogs(state: BrowseUiState, onAction: (BrowseAction) -> Unit) {
    val dismiss = { onAction(BrowseAction.DismissDialog) }
    when (val dialog = state.dialog) {
        null -> Unit
        BrowseDialog.Add -> AddSheet(onAction, dismiss)
        BrowseDialog.Sort -> SortSheet(state, onAction, dismiss)
        BrowseDialog.NewFolder -> NameSheet(
            title = stringResource(Res.string.docs_new_folder_title),
            actionLabel = stringResource(Res.string.docs_create),
            field = state.nameField,
            unchanged = false,
            onChange = { onAction(BrowseAction.NameChanged(it)) },
            onSubmit = { onAction(BrowseAction.SubmitName) },
            onDismiss = dismiss,
        )
        is BrowseDialog.Rename -> NameSheet(
            title = stringResource(Res.string.docs_rename_title),
            actionLabel = stringResource(Res.string.docs_rename_save),
            field = state.nameField,
            unchanged = state.nameField.fullName == dialog.originalName,
            onChange = { onAction(BrowseAction.NameChanged(it)) },
            onSubmit = { onAction(BrowseAction.SubmitName) },
            onDismiss = dismiss,
        )
        is BrowseDialog.Delete -> {
            val label = itemsLabel(dialog.count, dialog.firstName)
            ConfirmDialog(
                title = stringResource(Res.string.docs_delete_title, label),
                message = pluralStringResource(Res.plurals.docs_delete_message, dialog.count),
                confirmLabel = stringResource(Res.string.docs_delete_confirm),
                onConfirm = { onAction(BrowseAction.Delete) },
                onDismiss = dismiss,
                destructive = true,
            )
        }
        is BrowseDialog.Details -> FolderDetailsSheet(dialog.folder, dismiss)
        is BrowseDialog.MoveBlocked -> ConfirmDialog(
            title = stringResource(Res.string.docs_move_blocked_title),
            message = stringResource(Res.string.docs_move_blocked_message, dialog.names.joinToString(", "), dialog.destinationName),
            confirmLabel = stringResource(Res.string.docs_ok),
            onConfirm = dismiss,
            onDismiss = dismiss,
        )
    }
}

/** "“Budget.xlsx”" for one item, "3 items" for several. */
@Composable
internal fun itemsLabel(count: Int, firstName: String): String =
    if (count == 1) "\u201C$firstName\u201D" else pluralStringResource(Res.plurals.docs_items_count, count, count)

@Composable
private fun AddSheet(onAction: (BrowseAction) -> Unit, onDismiss: () -> Unit) {
    EdmsBottomSheet(onDismiss = onDismiss, title = stringResource(Res.string.docs_add)) {
        AddRow(EdmsIcons.FileUp, stringResource(Res.string.docs_add_upload_files)) { onAction(BrowseAction.UploadFiles) }
        AddRow(EdmsIcons.ImagePlus, stringResource(Res.string.docs_add_upload_photos)) { onAction(BrowseAction.UploadPhotos) }
        AddRow(EdmsIcons.ScanLine, stringResource(Res.string.docs_add_scan)) { onAction(BrowseAction.ScanDocument) }
        AddRow(EdmsIcons.FolderPlus, stringResource(Res.string.docs_add_new_folder)) { onAction(BrowseAction.ShowDialog(BrowseDialog.NewFolder)) }
    }
}

@Composable
private fun AddRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    ListRow(title = title, leading = { IconTile(icon) }, onClick = onClick, titleStrong = true)
}

@Composable
private fun SortSheet(state: BrowseUiState, onAction: (BrowseAction) -> Unit, onDismiss: () -> Unit) {
    EdmsBottomSheet(onDismiss = onDismiss, title = stringResource(Res.string.docs_sort)) {
        Column(Modifier.selectableGroup()) {
            sortOptions().forEach { (by, label) ->
                EdmsRadioRow(label, state.sortBy == by, { onAction(BrowseAction.SetSort(by, state.direction)) })
            }
        }
        Row(Modifier.padding(top = EdmsTheme.spacing.md)) {
            Text(stringResource(Res.string.docs_sort_direction), style = EdmsTheme.typography.overline, color = EdmsTheme.colors.textMuted)
        }
        Column(Modifier.selectableGroup()) {
            EdmsRadioRow(stringResource(Res.string.docs_sort_ascending), state.direction == SortDirection.ASCENDING, { onAction(BrowseAction.SetSort(state.sortBy, SortDirection.ASCENDING)) })
            EdmsRadioRow(stringResource(Res.string.docs_sort_descending), state.direction == SortDirection.DESCENDING, { onAction(BrowseAction.SetSort(state.sortBy, SortDirection.DESCENDING)) })
        }
    }
}

@Composable
private fun sortOptions(): List<Pair<SortBy, String>> = listOf(
    SortBy.NAME to stringResource(Res.string.docs_sort_name),
    SortBy.MODIFIED to stringResource(Res.string.docs_sort_date),
    SortBy.SIZE to stringResource(Res.string.docs_sort_size),
)

/** B3: New folder and Rename share this sheet. */
@Composable
internal fun NameSheet(
    title: String,
    actionLabel: String,
    field: NameField,
    unchanged: Boolean,
    onChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val requester = remember { FocusRequester() }
    val errorText = field.serverError ?: field.error?.message()
    EdmsBottomSheet(onDismiss = onDismiss, title = title, scrollable = false) {
        EdmsTextField(
            value = field.text,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(Res.string.docs_name_label),
            placeholder = stringResource(Res.string.docs_name_hint),
            error = errorText,
            trailing = extensionLabel(field.extension),
            enabled = !field.submitting,
            focusRequester = requester,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = EdmsTheme.spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
        ) {
            EdmsButton(stringResource(Res.string.docs_cancel), onDismiss, Modifier.weight(1f), style = ButtonStyle.Secondary)
            EdmsButton(
                actionLabel,
                onSubmit,
                Modifier.weight(1f),
                enabled = field.error == null && field.text.isNotBlank() && !unchanged,
                loading = field.submitting,
            )
        }
    }
}

@Composable
private fun FolderDetailsSheet(folder: Folder, onDismiss: () -> Unit) {
    EdmsBottomSheet(onDismiss = onDismiss, title = stringResource(Res.string.docs_details_title), subtitle = folder.name) {
        LabelValue(stringResource(Res.string.docs_details_items), pluralStringResource(Res.plurals.docs_items_count, folder.itemCount, folder.itemCount), Modifier.padding(vertical = EdmsTheme.spacing.sm))
        LabelValue(stringResource(Res.string.docs_details_modified), DateText.dateTime(folder.modifiedAt), Modifier.padding(vertical = EdmsTheme.spacing.sm))
        LabelValue(stringResource(Res.string.docs_details_modified_by), folder.modifiedBy.name, Modifier.padding(vertical = EdmsTheme.spacing.sm))
        LabelValue(stringResource(Res.string.docs_details_access), folder.permissions.access.label(), Modifier.padding(vertical = EdmsTheme.spacing.sm))
    }
}
