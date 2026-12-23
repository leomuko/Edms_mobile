package com.edmsplus.mobile.feature.workspacetools.recyclebin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSearchField
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.FileIcon
import com.edmsplus.mobile.core.designsystem.components.FolderIcon
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.DeletedItemId
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.tools.DeletedItem
import com.edmsplus.mobile.core.domain.tools.Protection
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.formatFileSize
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.workspacetools.previewPerson
import com.edmsplus.mobile.feature.workspacetools.resources.*
import kotlin.time.Clock
import kotlin.time.Instant
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Below this many days the countdown is highlighted. */
private const val SOON_DAYS = 3

@Composable
fun RecycleBinScreen(
    state: RecycleBinUiState,
    onAction: (RecycleBinAction) -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    EdmsScaffold(
        topBar = { EdmsTopBar(title = stringResource(Res.string.tools_bin_title), onBack = onBack) },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            EdmsSearchField(
                value = state.query,
                onValueChange = { onAction(RecycleBinAction.QueryChanged(it)) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.lg),
                placeholder = stringResource(Res.string.tools_bin_search),
            )
            StateHost(
                state = state.items,
                onRetry = { onAction(RecycleBinAction.Retry) },
                modifier = Modifier.fillMaxSize(),
                emptyWhen = { it.isEmpty() },
                empty = {
                    if (state.shownQuery.isBlank()) {
                        EmptyState(
                            title = stringResource(Res.string.tools_bin_empty),
                            message = stringResource(Res.string.tools_bin_empty_message),
                            icon = EdmsIcons.Trash,
                        )
                    } else {
                        EmptyState(title = stringResource(Res.string.tools_bin_no_match), icon = EdmsIcons.Search)
                    }
                },
            ) { items ->
                val now = remember(items) { Clock.System.now() }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(EdmsTheme.spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
                ) {
                    items(items, key = { it.id.value }) { item ->
                        DeletedItemCard(item, now, item.id in state.busy, onAction)
                    }
                }
            }
        }
    }
    state.pendingDelete?.let {
        DeleteForever(
            item = it,
            onConfirm = { onAction(RecycleBinAction.ConfirmDelete) },
            onDismiss = { onAction(RecycleBinAction.CancelDelete) },
        )
    }
}

@Composable
private fun DeletedItemCard(item: DeletedItem, now: Instant, busy: Boolean, onAction: (RecycleBinAction) -> Unit) {
    val formatter = remember { RelativeDateFormatter() }
    val days = BinRules.daysLeft(item.purgeAt, now)
    val size = if (item.isFolder) {
        val count = item.itemCount ?: 0
        "${stringResource(Res.string.tools_bin_folder)}, ${pluralStringResource(Res.plurals.tools_bin_items, count, count)}"
    } else {
        item.sizeBytes?.let(::formatFileSize)
    }
    EdmsCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
            ) {
                if (item.isFolder) FolderIcon(item.id.value) else FileIcon((item.kind ?: FileKind.OTHER).toUi())
                Column(Modifier.weight(1f)) {
                    Text(
                        item.name,
                        style = EdmsTheme.typography.bodyStrong,
                        color = EdmsTheme.colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    size?.let { Muted(it) }
                }
            }
            Muted(stringResource(Res.string.tools_bin_from, item.originalPath))
            Muted(
                stringResource(Res.string.tools_bin_deleted_by, item.deletedBy.name, formatter.format(item.deletedAt)),
            )
            // Protected items are not emptied, so a countdown would be misleading.
            if (BinRules.canDeletePermanently(item)) {
                StatusPill(
                    pluralStringResource(Res.plurals.tools_bin_days_left, days, days),
                    tone = if (days <= SOON_DAYS) Tone.Warning else Tone.Neutral,
                )
            }
            when (val protection = item.protection) {
                is Protection.LegalHold -> InfoBanner(
                    stringResource(Res.string.tools_hold_reason, protection.caseReference),
                    tone = Tone.Warning,
                    icon = EdmsIcons.Lock,
                )
                is Protection.Retention -> InfoBanner(
                    stringResource(Res.string.tools_retention_reason, DateText.date(protection.until)),
                    tone = Tone.Warning,
                    icon = EdmsIcons.Lock,
                )
                null -> Unit
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                EdmsButton(
                    text = stringResource(Res.string.tools_restore),
                    onClick = { onAction(RecycleBinAction.Restore(item)) },
                    style = ButtonStyle.Secondary,
                    enabled = !busy,
                    leadingIcon = EdmsIcons.RotateCcw,
                )
                if (BinRules.canDeletePermanently(item)) {
                    EdmsButton(
                        text = stringResource(Res.string.tools_delete_forever),
                        onClick = { onAction(RecycleBinAction.AskDelete(item)) },
                        style = ButtonStyle.Text,
                        enabled = !busy,
                    )
                }
            }
        }
    }
}

@Composable
private fun Muted(text: String) = Text(text, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)

private val previewState = RecycleBinUiState(
    items = LoadState.Content(
        listOf(
            DeletedItem(
                DeletedItemId("a"), "Supplier contract.pdf", false, FileKind.PDF, 120_000, null, "Legal / Suppliers",
                previewPerson, Instant.parse("2026-06-10T09:00:00Z"), Instant.parse("2026-07-10T09:00:00Z"),
                Protection.LegalHold("LH-2026-004"),
            ),
        ),
    ),
)

@Preview
@Composable
private fun RecycleBinLightPreview() = EdmsTheme(darkTheme = false) {
    RecycleBinScreen(previewState, {}, {}, SnackbarHostState())
}

@Preview
@Composable
private fun RecycleBinDarkPreview() = EdmsTheme(darkTheme = true) {
    RecycleBinScreen(previewState, {}, {}, SnackbarHostState())
}
