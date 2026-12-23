package com.edmsplus.mobile.feature.documents.browse

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.FileCard
import com.edmsplus.mobile.core.designsystem.components.FileRow
import com.edmsplus.mobile.core.designsystem.components.FolderIcon
import com.edmsplus.mobile.core.designsystem.components.FolderTile
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.MenuAction
import com.edmsplus.mobile.core.designsystem.components.OverflowMenu
import com.edmsplus.mobile.core.designsystem.components.SkeletonBox
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.Folder
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.ui.formatFileSize
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_action_copy
import com.edmsplus.mobile.feature.documents.resources.docs_action_delete
import com.edmsplus.mobile.feature.documents.resources.docs_action_details
import com.edmsplus.mobile.feature.documents.resources.docs_action_move
import com.edmsplus.mobile.feature.documents.resources.docs_action_rename
import com.edmsplus.mobile.feature.documents.resources.docs_file_meta
import com.edmsplus.mobile.feature.documents.resources.docs_folder_meta
import com.edmsplus.mobile.feature.documents.resources.docs_items_count
import com.edmsplus.mobile.feature.documents.resources.docs_search_hint
import com.edmsplus.mobile.feature.documents.resources.docs_selected
import com.edmsplus.mobile.feature.documents.support.ref
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The things an item row can do, built once per screen so rows stay cheap. */
internal class ItemCallbacks(
    val selecting: Boolean,
    val selection: Set<ItemRef>,
    val onOpenFolder: (Folder) -> Unit,
    val onOpenFile: (FileItem) -> Unit,
    val onToggle: (ItemRef) -> Unit,
    val onAction: (BrowseAction) -> Unit,
)

@Composable
internal fun rememberFormatter(): RelativeDateFormatter = remember { RelativeDateFormatter() }

@Composable
internal fun folderMeta(folder: Folder, formatter: RelativeDateFormatter): String = stringResource(
    Res.string.docs_folder_meta,
    pluralStringResource(Res.plurals.docs_items_count, folder.itemCount, folder.itemCount),
    formatter.format(folder.modifiedAt),
)

@Composable
internal fun fileMeta(file: FileItem, formatter: RelativeDateFormatter): String = stringResource(
    Res.string.docs_file_meta,
    formatter.format(file.modifiedAt),
    formatFileSize(file.sizeBytes),
    file.modifiedBy.name,
)

/** Row menu for a folder or file. Actions the user may not do are left out. */
@Composable
internal fun rowMenu(item: ItemRef, canEdit: Boolean, canDelete: Boolean, isFolder: Boolean, onAction: (BrowseAction) -> Unit, name: String): List<MenuAction> {
    val rename = stringResource(Res.string.docs_action_rename)
    val move = stringResource(Res.string.docs_action_move)
    val copy = stringResource(Res.string.docs_action_copy)
    val delete = stringResource(Res.string.docs_action_delete)
    val details = stringResource(Res.string.docs_action_details)
    return buildList {
        if (canEdit) add(MenuAction(rename, { onAction(BrowseAction.ShowDialog(BrowseDialog.Rename(item, name))) }, EdmsIcons.Pencil))
        if (canEdit) add(MenuAction(move, { onAction(BrowseAction.StartMove(listOf(item))) }, EdmsIcons.FolderInput))
        if (!isFolder) add(MenuAction(copy, { onAction(BrowseAction.StartCopy(listOf(item))) }, EdmsIcons.Copy))
        if (canDelete) add(MenuAction(delete, { onAction(BrowseAction.ConfirmDelete(listOf(item))) }, EdmsIcons.Trash, destructive = true))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SelectableBox(selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = EdmsTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(if (selected) colors.primaryContainer else colors.background)
            .semantics { this.selected = selected }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) { content() }
}

@Composable
internal fun FolderListRow(folder: Folder, formatter: RelativeDateFormatter, cb: ItemCallbacks, modifier: Modifier = Modifier) {
    val ref = folder.ref()
    val isSelected = ref in cb.selection
    SelectableBox(isSelected, onClick = { if (cb.selecting) cb.onToggle(ref) else cb.onOpenFolder(folder) }, onLongClick = { cb.onToggle(ref) }, modifier = modifier) {
        ListRow(
            title = folder.name,
            subtitle = folderMeta(folder, formatter),
            leading = { if (isSelected) SelectedMark() else FolderIcon(folder.id.value, size = 40.dp) },
            trailing = if (cb.selecting) null else ({
                OverflowMenu(rowMenu(ref, folder.permissions.canEdit, folder.permissions.canDelete, true, cb.onAction, folder.name))
            }),
        )
    }
}

@Composable
internal fun FileListRow(file: FileItem, formatter: RelativeDateFormatter, cb: ItemCallbacks, modifier: Modifier = Modifier) {
    val ref = file.ref()
    val isSelected = ref in cb.selection
    SelectableBox(isSelected, onClick = { if (cb.selecting) cb.onToggle(ref) else cb.onOpenFile(file) }, onLongClick = { cb.onToggle(ref) }, modifier = modifier) {
        FileRow(
            name = file.name,
            kind = file.kind.toUi(),
            meta = fileMeta(file, formatter),
            trailing = if (cb.selecting) ({ if (isSelected) SelectedMark() }) else ({
                OverflowMenu(rowMenu(ref, file.permissions.canEdit, file.permissions.canDelete, false, cb.onAction, file.name))
            }),
        )
    }
}

@Composable
private fun SelectedMark() {
    val colors = EdmsTheme.colors
    Box(Modifier.size(40.dp).clip(EdmsTheme.shapes.pill).background(colors.primary), contentAlignment = Alignment.Center) {
        Icon(EdmsIcons.Check, contentDescription = stringResource(Res.string.docs_selected), tint = colors.onPrimary, modifier = Modifier.size(20.dp))
    }
}

@Composable
internal fun FolderGridTile(folder: Folder, cb: ItemCallbacks, modifier: Modifier = Modifier) {
    val ref = folder.ref()
    val isSelected = ref in cb.selection
    SelectableBox(isSelected, onClick = { if (cb.selecting) cb.onToggle(ref) else cb.onOpenFolder(folder) }, onLongClick = { cb.onToggle(ref) }, modifier = modifier) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            // The tile's own click is replaced by the box, so a tap and a long press behave the same everywhere.
            FolderTile(folder.id.value, folder.name, onClick = { if (cb.selecting) cb.onToggle(ref) else cb.onOpenFolder(folder) })
        }
    }
}

@Composable
internal fun FileGridCard(file: FileItem, formatter: RelativeDateFormatter, cb: ItemCallbacks, modifier: Modifier = Modifier) {
    val ref = file.ref()
    val isSelected = ref in cb.selection
    SelectableBox(isSelected, onClick = { if (cb.selecting) cb.onToggle(ref) else cb.onOpenFile(file) }, onLongClick = { cb.onToggle(ref) }, modifier = modifier.padding(2.dp)) {
        FileCard(
            name = file.name,
            kind = file.kind.toUi(),
            meta = "${formatter.format(file.modifiedAt)} \u00B7 ${formatFileSize(file.sizeBytes)}",
            onClick = { if (cb.selecting) cb.onToggle(ref) else cb.onOpenFile(file) },
        )
    }
}

/** Recently changed files on the Documents tab root. */
@Composable
internal fun RecentStrip(files: List<FileItem>, formatter: RelativeDateFormatter, onOpen: (FileItem) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = EdmsTheme.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        items(files, key = { it.id.value }) { file ->
            FileCard(
                name = file.name,
                kind = file.kind.toUi(),
                meta = formatter.format(file.modifiedAt),
                onClick = { onOpen(file) },
                modifier = Modifier.width(RecentCardWidth),
            )
        }
    }
}

/** Holds the strip's place while it loads. */
@Composable
internal fun RecentStripSkeleton(modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier.clearAndSetSemantics {},
        contentPadding = PaddingValues(horizontal = EdmsTheme.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
        userScrollEnabled = false,
    ) {
        items(3) { SkeletonBox(Modifier.width(RecentCardWidth).height(RecentCardHeight), EdmsTheme.shapes.medium) }
    }
}

private val RecentCardWidth = 148.dp
private val RecentCardHeight = 128.dp

/** Looks like a search field but opens the Search screen. */
@Composable
internal fun SearchEntry(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = EdmsTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(EdmsTheme.shapes.medium)
            .background(colors.raised)
            .clickable(onClick = onClick)
            .padding(horizontal = EdmsTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
    ) {
        Icon(EdmsIcons.Search, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(20.dp))
        Text(stringResource(Res.string.docs_search_hint), style = EdmsTheme.typography.body, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun Crumb(label: String, current: Boolean, showSeparator: Boolean, onClick: () -> Unit) {
    val colors = EdmsTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showSeparator) Icon(EdmsIcons.ChevronRight, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = if (current) EdmsTheme.typography.bodyStrong else EdmsTheme.typography.body,
            color = if (current) colors.text else colors.primary,
            maxLines = 1,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(EdmsTheme.shapes.small)
                .clickable(enabled = !current, onClick = onClick)
                .padding(horizontal = EdmsTheme.spacing.sm, vertical = EdmsTheme.spacing.md),
        )
    }
}
