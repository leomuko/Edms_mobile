package com.edmsplus.mobile.feature.workspacetools.recyclebin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.domain.tools.DeletedItem
import com.edmsplus.mobile.feature.workspacetools.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** A file needs one confirmation; a folder takes many things with it, so it also needs a typed word. */
@Composable
internal fun DeleteForever(item: DeletedItem, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    if (!item.isFolder) {
        ConfirmDialog(
            title = stringResource(Res.string.tools_delete_title),
            message = stringResource(Res.string.tools_delete_message, item.name),
            confirmLabel = stringResource(Res.string.tools_delete_forever),
            onConfirm = onConfirm,
            onDismiss = onDismiss,
            destructive = true,
        )
        return
    }
    var typed by rememberSaveable(item.id.value) { mutableStateOf("") }
    val count = item.itemCount ?: 0
    EdmsBottomSheet(onDismiss = onDismiss, title = stringResource(Res.string.tools_delete_title)) {
        Column(
            Modifier.fillMaxWidth().padding(EdmsTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
        ) {
            Text(
                stringResource(
                    Res.string.tools_delete_folder_message,
                    item.name,
                    pluralStringResource(Res.plurals.tools_bin_items, count, count),
                ),
                style = EdmsTheme.typography.body,
                color = EdmsTheme.colors.text,
            )
            EdmsTextField(
                value = typed,
                onValueChange = { typed = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(Res.string.tools_delete_type_hint),
            )
            EdmsButton(
                text = stringResource(Res.string.tools_delete_forever),
                onClick = onConfirm,
                modifier = Modifier.fillMaxWidth(),
                style = ButtonStyle.Danger,
                enabled = BinRules.confirmsFolderDelete(typed),
            )
            EdmsButton(
                text = stringResource(Res.string.tools_cancel),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                style = ButtonStyle.Text,
            )
        }
    }
}
