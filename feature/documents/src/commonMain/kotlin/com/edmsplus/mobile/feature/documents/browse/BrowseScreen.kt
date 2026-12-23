package com.edmsplus.mobile.feature.documents.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ChipItem
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsFab
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.FilterChipRow
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.components.MenuAction
import com.edmsplus.mobile.core.designsystem.components.OverflowMenu
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.isCompactHeight
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.FolderContent
import com.edmsplus.mobile.core.domain.documents.ItemFilter
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.domain.profile.DocumentsLayout
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_action_copy
import com.edmsplus.mobile.feature.documents.resources.docs_action_delete
import com.edmsplus.mobile.feature.documents.resources.docs_action_details
import com.edmsplus.mobile.feature.documents.resources.docs_action_move
import com.edmsplus.mobile.feature.documents.resources.docs_action_rename
import com.edmsplus.mobile.feature.documents.resources.docs_add
import com.edmsplus.mobile.feature.documents.resources.docs_chip_all
import com.edmsplus.mobile.feature.documents.resources.docs_chip_files
import com.edmsplus.mobile.feature.documents.resources.docs_chip_folders
import com.edmsplus.mobile.feature.documents.resources.docs_empty_filtered_files
import com.edmsplus.mobile.feature.documents.resources.docs_empty_filtered_folders
import com.edmsplus.mobile.feature.documents.resources.docs_empty_folder
import com.edmsplus.mobile.feature.documents.resources.docs_empty_folder_hint
import com.edmsplus.mobile.feature.documents.resources.docs_empty_folder_readonly
import com.edmsplus.mobile.feature.documents.resources.docs_items_count
import com.edmsplus.mobile.feature.documents.resources.docs_layout_grid
import com.edmsplus.mobile.feature.documents.resources.docs_layout_list
import com.edmsplus.mobile.feature.documents.resources.docs_recent
import com.edmsplus.mobile.feature.documents.resources.docs_section_files
import com.edmsplus.mobile.feature.documents.resources.docs_section_folders
import com.edmsplus.mobile.feature.documents.resources.docs_select_all
import com.edmsplus.mobile.feature.documents.resources.docs_selected_count
import com.edmsplus.mobile.feature.documents.resources.docs_sort
import com.edmsplus.mobile.feature.documents.resources.docs_title
import com.edmsplus.mobile.feature.documents.support.ItemRights
import com.edmsplus.mobile.feature.documents.support.nameOf
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** B1 (root) and B2 (folder). Stateless: everything the user does goes out through [onAction]. */
@Composable
fun BrowseScreen(
    state: BrowseUiState,
    snackbarHost: SnackbarHostState,
    onAction: (BrowseAction) -> Unit,
    onBack: () -> Unit,
) {
    val content = state.loadedContent
    val canAdd = content?.folder?.permissions?.canEdit == true && !state.selecting
    EdmsScaffold(
        topBar = {
            if (state.selecting) SelectionBar(state, onAction) else BrowseTopBar(state, onAction, onBack)
        },
        floatingActionButton = {
            if (canAdd) EdmsFab(stringResource(Res.string.docs_add), EdmsIcons.Plus, { onAction(BrowseAction.ShowDialog(BrowseDialog.Add)) })
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHost) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            state.uploads?.let { UploadBanner(it, onAction) }
            StateHost(
                state = state.content,
                onRetry = { onAction(BrowseAction.Retry) },
                modifier = Modifier.weight(1f),
                skeleton = { ListSkeleton() },
            ) { loaded ->
                BrowseBody(state, loaded, onAction, padding)
            }
        }
    }
    BrowseDialogs(state, onAction)
}

@Composable
private fun BrowseTopBar(state: BrowseUiState, onAction: (BrowseAction) -> Unit, onBack: () -> Unit) {
    val content = state.loadedContent
    val title = if (state.isRoot) stringResource(Res.string.docs_title) else content?.folder?.name.orEmpty()
    val subtitle = content?.folder?.itemCount?.let { pluralStringResource(Res.plurals.docs_items_count, it, it) }
    EdmsTopBar(title = title, subtitle = subtitle.takeUnless { state.isRoot }, onBack = if (state.isRoot) null else onBack) {
        EdmsIconButton(EdmsIcons.ArrowUpDown, stringResource(Res.string.docs_sort), { onAction(BrowseAction.ShowDialog(BrowseDialog.Sort)) })
        val grid = state.layout == DocumentsLayout.GRID
        EdmsIconButton(
            icon = if (grid) EdmsIcons.List else EdmsIcons.LayoutGrid,
            contentDescription = stringResource(if (grid) Res.string.docs_layout_list else Res.string.docs_layout_grid),
            onClick = { onAction(BrowseAction.SetLayout(if (grid) DocumentsLayout.LIST else DocumentsLayout.GRID)) },
        )
        if (content != null && !state.isRoot) OverflowMenu(folderMenu(state, content, onAction))
    }
}

/** The current folder's own menu. Rename, move and delete are left out without permission. */
@Composable
private fun folderMenu(state: BrowseUiState, content: FolderContent, onAction: (BrowseAction) -> Unit): List<MenuAction> {
    val folder = content.folder
    val self = ItemRef.Folder(folder.id)
    val rename = stringResource(Res.string.docs_action_rename)
    val move = stringResource(Res.string.docs_action_move)
    val details = stringResource(Res.string.docs_action_details)
    val delete = stringResource(Res.string.docs_action_delete)
    return buildList {
        if (folder.permissions.canEdit) add(MenuAction(rename, { onAction(BrowseAction.ShowDialog(BrowseDialog.Rename(self, folder.name))) }, EdmsIcons.Pencil))
        if (folder.permissions.canEdit) add(MenuAction(move, { onAction(BrowseAction.StartMove(listOf(self))) }, EdmsIcons.FolderInput))
        add(MenuAction(details, { onAction(BrowseAction.ShowDialog(BrowseDialog.Details(folder))) }, EdmsIcons.Info))
        if (folder.permissions.canDelete) add(MenuAction(delete, { onAction(BrowseAction.ConfirmDelete(listOf(self))) }, EdmsIcons.Trash, destructive = true))
    }
}

@Composable
private fun SelectionBar(state: BrowseUiState, onAction: (BrowseAction) -> Unit) {
    val content = state.loadedContent
    val rights = content?.let { ItemRights.of(it, state.selection) }
    val items = state.selection.toList()
    val onlyFiles = state.selection.none { it is ItemRef.Folder }
    EdmsTopBar(
        title = stringResource(Res.string.docs_selected_count, state.selection.size),
        onBack = { onAction(BrowseAction.ClearSelection) },
    ) {
        EdmsIconButton(EdmsIcons.CheckCheck, stringResource(Res.string.docs_select_all), { onAction(BrowseAction.SelectAll) })
        val single = items.singleOrNull()
        val singleName = single?.let { content?.nameOf(it) }
        if (rights?.canEdit == true && single != null && singleName != null) {
            EdmsIconButton(EdmsIcons.Pencil, stringResource(Res.string.docs_action_rename), { onAction(BrowseAction.ShowDialog(BrowseDialog.Rename(single, singleName))) })
        }
        if (rights?.canEdit == true) EdmsIconButton(EdmsIcons.FolderInput, stringResource(Res.string.docs_action_move), { onAction(BrowseAction.StartMove(items)) })
        if (onlyFiles) EdmsIconButton(EdmsIcons.Copy, stringResource(Res.string.docs_action_copy), { onAction(BrowseAction.StartCopy(items)) })
        if (rights?.canDelete == true) EdmsIconButton(EdmsIcons.Trash, stringResource(Res.string.docs_action_delete), { onAction(BrowseAction.ConfirmDelete(items)) })
    }
}

@Composable
private fun BrowseBody(state: BrowseUiState, content: FolderContent, onAction: (BrowseAction) -> Unit, padding: PaddingValues) {
    val formatter = rememberFormatter()
    val callbacks = ItemCallbacks(
        selecting = state.selecting,
        selection = state.selection,
        onOpenFolder = { onAction(BrowseAction.OpenFolder(it.id)) },
        onOpenFile = { onAction(BrowseAction.OpenFile(it.id)) },
        onToggle = { onAction(BrowseAction.ToggleSelect(it)) },
        onAction = onAction,
    )
    val bottom = PaddingValues(bottom = padding.calculateBottomPadding() + FAB_CLEARANCE)
    val isEmpty = content.folders.isEmpty() && content.files.isEmpty()
    val toolbar: @Composable () -> Unit = {
        if (state.isRoot) {
            SearchEntry({ onAction(BrowseAction.OpenSearch) }, Modifier.padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm))
        } else {
            Column {
                Breadcrumbs(content, onAction)
                FilterBar(state, content, onAction)
            }
        }
    }
    // With little height (landscape) the search and chips scroll away with the list instead of staying put.
    val pinned = !isCompactHeight()
    val scrolling = toolbar.takeUnless { pinned }
    Column(Modifier.fillMaxSize().then(if (!pinned && isEmpty) Modifier.verticalScroll(rememberScrollState()) else Modifier)) {
        if (pinned || isEmpty) toolbar()
        Box(if (!pinned && isEmpty) Modifier else Modifier.weight(1f)) {
            when {
                isEmpty -> EmptyContent(state, content)
                state.layout == DocumentsLayout.GRID -> GridBody(state, content, formatter, callbacks, onAction, bottom, scrolling)
                else -> ListBody(state, content, formatter, callbacks, onAction, bottom, scrolling)
            }
        }
    }
}

@Composable
private fun Breadcrumbs(content: FolderContent, onAction: (BrowseAction) -> Unit) {
    val rootLabel = stringResource(Res.string.docs_title)
    val crumbs = listOf(ChipItem("root", rootLabel)) + content.breadcrumbs.map { ChipItem(it.folderId.value, it.name) }
    LazyRow(
        contentPadding = PaddingValues(horizontal = EdmsTheme.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs),
    ) {
        items(crumbs.size, key = { crumbs[it].id }) { index ->
            val crumb = crumbs[index]
            val last = index == crumbs.lastIndex
            Crumb(crumb.label, last, showSeparator = index > 0) {
                if (!last) onAction(BrowseAction.OpenCrumb(FolderId(crumb.id)))
            }
        }
    }
}

@Composable
private fun FilterBar(state: BrowseUiState, content: FolderContent, onAction: (BrowseAction) -> Unit) {
    val chips = listOf(
        ChipItem(ItemFilter.ALL.name, stringResource(Res.string.docs_chip_all)),
        ChipItem(ItemFilter.FOLDERS.name, stringResource(Res.string.docs_chip_folders), content.folderCount),
        ChipItem(ItemFilter.FILES.name, stringResource(Res.string.docs_chip_files), content.fileCount),
    )
    FilterChipRow(chips, state.filter.name, { onAction(BrowseAction.SetFilter(ItemFilter.valueOf(it))) })
}

@Composable
private fun EmptyContent(state: BrowseUiState, content: FolderContent) {
    val canAdd = content.folder.permissions.canEdit
    when {
        state.filter == ItemFilter.FILES && content.fileCount == 0 && content.folderCount > 0 ->
            EmptyState(stringResource(Res.string.docs_empty_filtered_files), icon = EdmsIcons.Files)
        state.filter == ItemFilter.FOLDERS && content.folderCount == 0 && content.fileCount > 0 ->
            EmptyState(stringResource(Res.string.docs_empty_filtered_folders), icon = EdmsIcons.FolderOpen)
        else -> EmptyState(
            title = stringResource(Res.string.docs_empty_folder),
            message = stringResource(if (canAdd) Res.string.docs_empty_folder_hint else Res.string.docs_empty_folder_readonly),
            icon = EdmsIcons.FolderOpen,
        )
    }
}

@Composable
private fun ListBody(
    state: BrowseUiState,
    content: FolderContent,
    formatter: RelativeDateFormatter,
    cb: ItemCallbacks,
    onAction: (BrowseAction) -> Unit,
    bottom: PaddingValues,
    toolbar: (@Composable () -> Unit)?,
) {
    val recent = recentFiles(state)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = bottom) {
        if (toolbar != null) item(key = "toolbar") { toolbar() }
        if (recent != null) item(key = "recent") { RecentBlock(recent, formatter, onAction) }
        if (content.folders.isNotEmpty() && state.isRoot) item(key = "h-folders") { SectionTitle(stringResource(Res.string.docs_section_folders)) }
        items(content.folders, key = { "d-" + it.id.value }) { FolderListRow(it, formatter, cb) }
        if (content.files.isNotEmpty() && state.isRoot) item(key = "h-files") { SectionTitle(stringResource(Res.string.docs_section_files)) }
        items(content.files, key = { "f-" + it.id.value }) { FileListRow(it, formatter, cb) }
    }
}

@Composable
private fun GridBody(
    state: BrowseUiState,
    content: FolderContent,
    formatter: RelativeDateFormatter,
    cb: ItemCallbacks,
    onAction: (BrowseAction) -> Unit,
    bottom: PaddingValues,
    toolbar: (@Composable () -> Unit)?,
) {
    val recent = recentFiles(state)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(GRID_CELL),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = EdmsTheme.spacing.lg, end = EdmsTheme.spacing.lg, bottom = bottom.calculateBottomPadding()),
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
    ) {
        if (toolbar != null) item(key = "toolbar", span = { GridItemSpan(maxLineSpan) }) { toolbar() }
        if (recent != null) item(key = "recent", span = { GridItemSpan(maxLineSpan) }) { RecentBlock(recent, formatter, onAction) }
        if (content.folders.isNotEmpty() && state.isRoot) item(key = "h-folders", span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(Res.string.docs_section_folders)) }
        items(content.folders, key = { "d-" + it.id.value }) { FolderGridTile(it, cb) }
        if (content.files.isNotEmpty() && state.isRoot) item(key = "h-files", span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(Res.string.docs_section_files)) }
        items(content.files, key = { "f-" + it.id.value }) { FileGridCard(it, formatter, cb) }
    }
}

/**
 * The recent files block, or null when there is none: inside a folder, nothing recent, or the load failed.
 * It is there while loading too. Added later, it would land above the list's place and start out of sight.
 */
private fun recentFiles(state: BrowseUiState): LoadState<List<FileItem>>? = state.recent.takeIf {
    state.isRoot && (it == LoadState.Loading || !it.contentOrNull().isNullOrEmpty())
}

@Composable
private fun RecentBlock(files: LoadState<List<FileItem>>, formatter: RelativeDateFormatter, onAction: (BrowseAction) -> Unit) {
    Column {
        SectionTitle(stringResource(Res.string.docs_recent))
        when (val loaded = files.contentOrNull()) {
            null -> RecentStripSkeleton()
            else -> RecentStrip(loaded, formatter, { onAction(BrowseAction.OpenFile(it.id)) })
        }
        EdmsDivider(Modifier.padding(top = EdmsTheme.spacing.md))
    }
}

@Composable
private fun SectionTitle(text: String) {
    SectionHeader(text, Modifier.padding(horizontal = EdmsTheme.spacing.lg))
}

private val FAB_CLEARANCE = 88.dp
private val GRID_CELL = 112.dp
