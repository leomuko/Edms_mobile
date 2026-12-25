package com.edmsplus.mobile.feature.documents.picker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.FolderIcon
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.DestinationCheck
import com.edmsplus.mobile.core.domain.documents.FolderContent
import com.edmsplus.mobile.core.navigation.FolderPickerPurpose
import com.edmsplus.mobile.feature.documents.browse.Crumb
import com.edmsplus.mobile.feature.documents.browse.NameSheet
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_create
import com.edmsplus.mobile.feature.documents.resources.docs_items_count
import com.edmsplus.mobile.feature.documents.resources.docs_new_folder
import com.edmsplus.mobile.feature.documents.resources.docs_new_folder_title
import com.edmsplus.mobile.feature.documents.resources.docs_picker_copy_here
import com.edmsplus.mobile.feature.documents.resources.docs_picker_copy_title
import com.edmsplus.mobile.feature.documents.resources.docs_picker_empty
import com.edmsplus.mobile.feature.documents.resources.docs_picker_empty_hint
import com.edmsplus.mobile.feature.documents.resources.docs_picker_move_here
import com.edmsplus.mobile.feature.documents.resources.docs_picker_move_title
import com.edmsplus.mobile.feature.documents.resources.docs_picker_upload_here
import com.edmsplus.mobile.feature.documents.resources.docs_picker_upload_title
import com.edmsplus.mobile.feature.documents.resources.docs_refuse_inside
import com.edmsplus.mobile.feature.documents.resources.docs_refuse_no_permission
import com.edmsplus.mobile.feature.documents.resources.docs_refuse_same
import com.edmsplus.mobile.feature.documents.resources.docs_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** B9. Stateless: browse from the root, create a folder, and choose where the items go. */
@Composable
fun FolderPickerScreen(
    state: PickerUiState,
    snackbarHost: SnackbarHostState,
    onAction: (PickerAction) -> Unit,
) {
    val content = (state.content as? LoadState.Content)?.value
    val canCreate = content?.folder?.permissions?.canEdit == true
    EdmsScaffold(
        topBar = {
            EdmsTopBar(
                title = stringResource(
                    when (state.purpose) {
                        FolderPickerPurpose.Move -> Res.string.docs_picker_move_title
                        FolderPickerPurpose.Copy -> Res.string.docs_picker_copy_title
                        FolderPickerPurpose.UploadDestination -> Res.string.docs_picker_upload_title
                    },
                ),
                subtitle = content?.folder?.name,
                onBack = { onAction(PickerAction.Up) },
            ) {
                if (canCreate) EdmsIconButton(EdmsIcons.FolderPlus, stringResource(Res.string.docs_new_folder), { onAction(PickerAction.OpenNewFolder) })
            }
        },
        bottomBar = { ChooseBar(state, onAction) },
        snackbarHost = { EdmsSnackbarHost(snackbarHost) },
    ) { padding ->
        StateHost(
            state = state.content,
            onRetry = { onAction(PickerAction.Retry) },
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()),
        ) { loaded ->
            val folders = loaded.folders
            Column {
                PathRow(loaded, onAction)
                if (folders.isEmpty()) {
                    EmptyState(stringResource(Res.string.docs_picker_empty), message = stringResource(Res.string.docs_picker_empty_hint), icon = EdmsIcons.FolderOpen)
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = EdmsTheme.spacing.lg)) {
                        items(folders, key = { it.id.value }) { folder ->
                            ListRow(
                                title = folder.name,
                                subtitle = pluralStringResource(Res.plurals.docs_items_count, folder.itemCount, folder.itemCount),
                                leading = { FolderIcon(folder.id.value, size = 40.dp) },
                                trailing = { Icon(EdmsIcons.ChevronRight, null, tint = EdmsTheme.colors.textMuted) },
                                onClick = { onAction(PickerAction.Open(folder.id)) },
                            )
                        }
                    }
                }
            }
        }
    }
    if (state.newFolderOpen) {
        NameSheet(
            title = stringResource(Res.string.docs_new_folder_title),
            actionLabel = stringResource(Res.string.docs_create),
            field = state.nameField,
            unchanged = false,
            onChange = { onAction(PickerAction.NameChanged(it)) },
            onSubmit = { onAction(PickerAction.CreateFolder) },
            onDismiss = { onAction(PickerAction.DismissNewFolder) },
        )
    }
}

@Composable
private fun PathRow(content: FolderContent, onAction: (PickerAction) -> Unit) {
    val root = stringResource(Res.string.docs_title)
    val names = listOf(FolderId.Root to root) + content.breadcrumbs.map { it.folderId to it.name }
    LazyRow(contentPadding = PaddingValues(horizontal = EdmsTheme.spacing.lg), horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
        itemsIndexed(names, key = { _, it -> it.first.value }) { index, (id, name) ->
            val last = index == names.lastIndex
            Crumb(name, last, showSeparator = index > 0) { if (!last) onAction(PickerAction.Open(id)) }
        }
    }
}

@Composable
private fun ChooseBar(state: PickerUiState, onAction: (PickerAction) -> Unit) {
    val reason = when (state.check) {
        DestinationCheck.SameFolder -> Res.string.docs_refuse_same
        DestinationCheck.InsideItself -> Res.string.docs_refuse_inside
        DestinationCheck.NoPermission -> Res.string.docs_refuse_no_permission
        DestinationCheck.Allowed, null -> null
    }
    Column {
        BottomActionBar {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                if (reason != null) InfoBanner(stringResource(reason), tone = Tone.Warning)
                EdmsButton(
                    text = stringResource(
                        when (state.purpose) {
                            FolderPickerPurpose.Move -> Res.string.docs_picker_move_here
                            FolderPickerPurpose.Copy -> Res.string.docs_picker_copy_here
                            FolderPickerPurpose.UploadDestination -> Res.string.docs_picker_upload_here
                        },
                    ),
                    onClick = { onAction(PickerAction.Choose) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.check == DestinationCheck.Allowed,
                )
            }
        }
    }
}
