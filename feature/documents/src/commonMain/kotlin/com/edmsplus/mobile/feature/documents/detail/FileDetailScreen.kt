package com.edmsplus.mobile.feature.documents.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.FileIcon
import com.edmsplus.mobile.core.designsystem.components.LabelValue
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.MenuAction
import com.edmsplus.mobile.core.designsystem.components.OverflowMenu
import com.edmsplus.mobile.core.designsystem.components.SegmentedTab
import com.edmsplus.mobile.core.designsystem.components.SegmentedTabs
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.isLargeText
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.FileDetail
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.formatFileSize
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.documents.browse.NameSheet
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_action_copy
import com.edmsplus.mobile.feature.documents.resources.docs_action_delete
import com.edmsplus.mobile.feature.documents.resources.docs_action_move
import com.edmsplus.mobile.feature.documents.resources.docs_action_rename
import com.edmsplus.mobile.feature.documents.resources.docs_activity_empty
import com.edmsplus.mobile.feature.documents.resources.docs_delete_confirm
import com.edmsplus.mobile.feature.documents.resources.docs_delete_message
import com.edmsplus.mobile.feature.documents.resources.docs_delete_title
import com.edmsplus.mobile.feature.documents.resources.docs_detail_access
import com.edmsplus.mobile.feature.documents.resources.docs_detail_created
import com.edmsplus.mobile.feature.documents.resources.docs_detail_location
import com.edmsplus.mobile.feature.documents.resources.docs_detail_modified
import com.edmsplus.mobile.feature.documents.resources.docs_detail_owner
import com.edmsplus.mobile.feature.documents.resources.docs_download
import com.edmsplus.mobile.feature.documents.resources.docs_file_summary
import com.edmsplus.mobile.feature.documents.resources.docs_file_title
import com.edmsplus.mobile.feature.documents.resources.docs_more
import com.edmsplus.mobile.feature.documents.resources.docs_move_blocked_message
import com.edmsplus.mobile.feature.documents.resources.docs_move_blocked_title
import com.edmsplus.mobile.feature.documents.resources.docs_ok
import com.edmsplus.mobile.feature.documents.resources.docs_open
import com.edmsplus.mobile.feature.documents.resources.docs_rename_save
import com.edmsplus.mobile.feature.documents.resources.docs_rename_title
import com.edmsplus.mobile.feature.documents.resources.docs_share
import com.edmsplus.mobile.feature.documents.resources.docs_tab_activity
import com.edmsplus.mobile.feature.documents.resources.docs_tab_details
import com.edmsplus.mobile.feature.documents.resources.docs_tab_versions
import com.edmsplus.mobile.feature.documents.resources.docs_title
import com.edmsplus.mobile.feature.documents.resources.docs_version_current
import com.edmsplus.mobile.feature.documents.resources.docs_version_label
import com.edmsplus.mobile.feature.documents.resources.docs_version_meta
import com.edmsplus.mobile.feature.documents.support.label
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** B4. Actions the user may not do are absent: Share, Download and each entry of More. */
@Composable
fun FileDetailScreen(
    state: DetailUiState,
    snackbarHost: SnackbarHostState,
    onBack: () -> Unit,
    onAction: (DetailAction) -> Unit,
) {
    EdmsScaffold(
        topBar = { EdmsTopBar(stringResource(Res.string.docs_file_title), onBack = onBack) },
        snackbarHost = { EdmsSnackbarHost(snackbarHost) },
    ) { padding ->
        StateHost(
            state = state.file,
            onRetry = { onAction(DetailAction.Retry) },
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            skeleton = { DetailSkeleton() },
        ) { detail ->
            DetailBody(state, detail, padding.calculateBottomPadding(), onAction)
        }
    }
    DetailDialogs(state, onAction)
}

@Composable
private fun DetailBody(state: DetailUiState, detail: FileDetail, bottom: Dp, onAction: (DetailAction) -> Unit) {
    val file = detail.file
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = bottom + EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.lg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            FileIcon(file.kind.toUi(), size = 88.dp)
            Text(file.name, style = EdmsTheme.typography.heading, color = EdmsTheme.colors.text, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(Res.string.docs_file_summary, file.kind.label(), formatFileSize(file.sizeBytes), file.version),
                style = EdmsTheme.typography.bodySmall,
                color = EdmsTheme.colors.textMuted,
            )
        }
        EdmsButton(stringResource(Res.string.docs_open), { onAction(DetailAction.Open) }, Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.lg), leadingIcon = EdmsIcons.Eye)
        ActionRow(state, detail, onAction)
        SegmentedTabs(
            tabs = listOf(
                SegmentedTab(stringResource(Res.string.docs_tab_details)),
                SegmentedTab(stringResource(Res.string.docs_tab_versions)),
                SegmentedTab(stringResource(Res.string.docs_tab_activity)),
            ),
            selectedIndex = state.tab.ordinal,
            onSelect = { onAction(DetailAction.SelectTab(DetailTab.entries[it])) },
            modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
        )
        when (state.tab) {
            DetailTab.Details -> DetailsTab(detail, onAction)
            DetailTab.Versions -> VersionsTab(state, onAction)
            DetailTab.Activity -> ActivityTab(state, onAction)
        }
    }
}

@Composable
private fun ActionRow(state: DetailUiState, detail: FileDetail, onAction: (DetailAction) -> Unit) {
    val p = detail.file.permissions
    val rename = stringResource(Res.string.docs_action_rename)
    val move = stringResource(Res.string.docs_action_move)
    val copy = stringResource(Res.string.docs_action_copy)
    val delete = stringResource(Res.string.docs_action_delete)
    val more = buildList {
        if (p.canEdit) add(MenuAction(rename, { onAction(DetailAction.OpenRename) }, EdmsIcons.Pencil))
        if (p.canEdit) add(MenuAction(move, { onAction(DetailAction.StartMove) }, EdmsIcons.FolderInput))
        add(MenuAction(copy, { onAction(DetailAction.StartCopy) }, EdmsIcons.Copy))
        if (p.canDelete) add(MenuAction(delete, { onAction(DetailAction.ConfirmDelete) }, EdmsIcons.Trash, destructive = true))
    }
    val download: @Composable (Modifier) -> Unit = { modifier ->
        EdmsButton(
            stringResource(Res.string.docs_download),
            { onAction(DetailAction.Download) },
            modifier,
            style = ButtonStyle.Secondary,
            leadingIcon = EdmsIcons.Download,
            loading = state.busy && state.dialog == null,
        )
    }
    val stacked = isLargeText()
    Column(Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.lg), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
        if (p.canDownload && stacked) download(Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            if (p.canShare) EdmsButton(stringResource(Res.string.docs_share), { onAction(DetailAction.OpenShare) }, Modifier.weight(1f), style = ButtonStyle.Secondary, leadingIcon = EdmsIcons.Share2)
            if (p.canDownload && !stacked) download(Modifier.weight(1f))
            OverflowMenu(more, contentDescription = stringResource(Res.string.docs_more))
        }
    }
}

@Composable
private fun DetailsTab(detail: FileDetail, onAction: (DetailAction) -> Unit) {
    val file = detail.file
    Column(Modifier.padding(horizontal = EdmsTheme.spacing.lg)) {
        val place = (listOf(stringResource(Res.string.docs_title)) + detail.location.map { it.name }).joinToString(" / ")
        LabelValue(stringResource(Res.string.docs_detail_location)) {
            Text(
                place,
                style = EdmsTheme.typography.body,
                color = EdmsTheme.colors.primary,
                modifier = Modifier
                    .clickable { onAction(DetailAction.OpenFolder(detail.location.lastOrNull()?.folderId ?: file.folderId ?: FolderId.Root)) }
                    .padding(vertical = EdmsTheme.spacing.sm),
            )
        }
        LabelValue(stringResource(Res.string.docs_detail_owner), file.owner.name, Modifier.padding(vertical = EdmsTheme.spacing.sm))
        LabelValue(stringResource(Res.string.docs_detail_created), DateText.dateTime(file.createdAt), Modifier.padding(vertical = EdmsTheme.spacing.sm))
        LabelValue(stringResource(Res.string.docs_detail_modified), "${DateText.dateTime(file.modifiedAt)} \u00B7 ${file.modifiedBy.name}", Modifier.padding(vertical = EdmsTheme.spacing.sm))
        LabelValue(stringResource(Res.string.docs_detail_access), file.permissions.access.label(), Modifier.padding(vertical = EdmsTheme.spacing.sm))
    }
}

@Composable
private fun VersionsTab(state: DetailUiState, onAction: (DetailAction) -> Unit) {
    val formatter = androidx.compose.runtime.remember { RelativeDateFormatter() }
    StateHost(state.versions, onRetry = { onAction(DetailAction.Retry) }, modifier = Modifier.fillMaxWidth(), skeleton = { DetailSkeleton() }) { versions ->
        Column {
            versions.sortedByDescending { it.number }.forEach { version ->
                ListRow(
                    title = stringResource(Res.string.docs_version_label, version.number),
                    subtitle = stringResource(Res.string.docs_version_meta, version.createdBy.name, formatter.format(version.createdAt)),
                    meta = version.note,
                    trailing = if (version.isCurrent) ({ StatusPill(stringResource(Res.string.docs_version_current), tone = Tone.Success) }) else null,
                    onClick = { onAction(DetailAction.OpenVersion(version.id)) },
                )
            }
        }
    }
}

@Composable
private fun ActivityTab(state: DetailUiState, onAction: (DetailAction) -> Unit) {
    val formatter = androidx.compose.runtime.remember { RelativeDateFormatter() }
    StateHost(
        state.activity,
        onRetry = { onAction(DetailAction.Retry) },
        modifier = Modifier.fillMaxWidth(),
        skeleton = { DetailSkeleton() },
        emptyWhen = { it.isEmpty() },
        empty = { EmptyState(stringResource(Res.string.docs_activity_empty), icon = EdmsIcons.History) },
    ) { events ->
        Column {
            events.forEach { event ->
                Row(Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm), horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
                    Avatar(event.actor.name, size = 32.dp, colorKey = event.actor.avatarSeed.toString())
                    Column(Modifier.weight(1f)) {
                        Text("${event.actor.name} ${event.text}", style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)
                        Text(formatter.format(event.at), style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailDialogs(state: DetailUiState, onAction: (DetailAction) -> Unit) {
    val dismiss = { onAction(DetailAction.Dismiss) }
    val name = (state.file as? LoadState.Content)?.value?.file?.name.orEmpty()
    when (val dialog = state.dialog) {
        null -> Unit
        DetailDialog.Rename -> NameSheet(
            title = stringResource(Res.string.docs_rename_title),
            actionLabel = stringResource(Res.string.docs_rename_save),
            field = state.nameField,
            unchanged = state.nameField.text.trim() == name,
            onChange = { onAction(DetailAction.NameChanged(it)) },
            onSubmit = { onAction(DetailAction.SubmitName) },
            onDismiss = dismiss,
        )
        DetailDialog.Delete -> ConfirmDialog(
            title = stringResource(Res.string.docs_delete_title, "\u201C$name\u201D"),
            message = pluralStringResource(Res.plurals.docs_delete_message, 1),
            confirmLabel = stringResource(Res.string.docs_delete_confirm),
            onConfirm = { onAction(DetailAction.Delete) },
            onDismiss = dismiss,
            destructive = true,
        )
        is DetailDialog.Blocked -> ConfirmDialog(
            title = stringResource(Res.string.docs_move_blocked_title),
            message = stringResource(Res.string.docs_move_blocked_message, dialog.names.joinToString(", "), dialog.destination),
            confirmLabel = stringResource(Res.string.docs_ok),
            onConfirm = dismiss,
            onDismiss = dismiss,
        )
        is DetailDialog.Share -> ShareSheet(dialog.info, state.busy, onAction, dismiss)
    }
}
