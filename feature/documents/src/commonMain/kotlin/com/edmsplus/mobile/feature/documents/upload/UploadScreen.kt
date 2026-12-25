package com.edmsplus.mobile.feature.documents.upload

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.FileIcon
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.MiddleEllipsisText
import com.edmsplus.mobile.core.designsystem.components.ProgressBar
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.ui.formatFileSize
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_add_scan
import com.edmsplus.mobile.feature.documents.resources.docs_add_upload_files
import com.edmsplus.mobile.feature.documents.resources.docs_add_upload_photos
import com.edmsplus.mobile.feature.documents.resources.docs_cancel
import com.edmsplus.mobile.feature.documents.resources.docs_done
import com.edmsplus.mobile.feature.documents.resources.docs_remove
import com.edmsplus.mobile.feature.documents.resources.docs_retry
import com.edmsplus.mobile.feature.documents.resources.docs_title
import com.edmsplus.mobile.feature.documents.resources.docs_upload_all_done
import com.edmsplus.mobile.feature.documents.resources.docs_upload_cancel_all
import com.edmsplus.mobile.feature.documents.resources.docs_upload_cancelled
import com.edmsplus.mobile.feature.documents.resources.docs_upload_cancelled_count
import com.edmsplus.mobile.feature.documents.resources.docs_upload_change
import com.edmsplus.mobile.feature.documents.resources.docs_upload_choose_hint
import com.edmsplus.mobile.feature.documents.resources.docs_upload_choose_title
import com.edmsplus.mobile.feature.documents.resources.docs_upload_destination
import com.edmsplus.mobile.feature.documents.resources.docs_upload_failed_count
import com.edmsplus.mobile.feature.documents.resources.docs_upload_file_name
import com.edmsplus.mobile.feature.documents.resources.docs_upload_leave_confirm
import com.edmsplus.mobile.feature.documents.resources.docs_upload_leave_message
import com.edmsplus.mobile.feature.documents.resources.docs_upload_leave_stay
import com.edmsplus.mobile.feature.documents.resources.docs_upload_leave_title
import com.edmsplus.mobile.feature.documents.resources.docs_upload_no_permission
import com.edmsplus.mobile.feature.documents.resources.docs_upload_percent
import com.edmsplus.mobile.feature.documents.resources.docs_upload_retry_failed
import com.edmsplus.mobile.feature.documents.resources.docs_upload_start
import com.edmsplus.mobile.feature.documents.resources.docs_upload_summary
import com.edmsplus.mobile.feature.documents.resources.docs_upload_title
import com.edmsplus.mobile.feature.documents.resources.docs_upload_uploaded
import com.edmsplus.mobile.feature.documents.resources.docs_uploaded_count
import com.edmsplus.mobile.feature.documents.support.JobState
import com.edmsplus.mobile.feature.documents.support.UploadJob
import com.edmsplus.mobile.feature.documents.support.extensionLabel
import com.edmsplus.mobile.feature.documents.support.message
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** B6: pick sources, review, upload with progress, then a summary. */
@Composable
fun UploadScreen(state: UploadUiState, snackbarHost: SnackbarHostState, onAction: (UploadAction) -> Unit) {
    EdmsScaffold(
        topBar = { EdmsTopBar(stringResource(Res.string.docs_upload_title), onBack = { onAction(UploadAction.BackPressed) }) },
        bottomBar = { UploadBottomBar(state, onAction) },
        snackbarHost = { EdmsSnackbarHost(snackbarHost) },
    ) { padding ->
        val modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())
            .consumeWindowInsets(padding).imePadding()
        when (val phase = state.phase) {
            UploadPhase.Choosing -> ChooseSources(modifier, onAction)
            UploadPhase.Review -> ReviewList(state, modifier, onAction)
            is UploadPhase.Progress -> ProgressList(state, modifier, onAction)
        }
    }
    if (state.confirmLeave) {
        ConfirmDialog(
            title = stringResource(Res.string.docs_upload_leave_title),
            message = stringResource(Res.string.docs_upload_leave_message),
            confirmLabel = stringResource(Res.string.docs_upload_leave_confirm),
            dismissLabel = stringResource(Res.string.docs_upload_leave_stay),
            onConfirm = { onAction(UploadAction.Leave) },
            onDismiss = { onAction(UploadAction.StayHere) },
        )
    }
}

@Composable
private fun ChooseSources(modifier: Modifier, onAction: (UploadAction) -> Unit) {
    Column(modifier) {
        EmptyState(
            title = stringResource(Res.string.docs_upload_choose_title),
            message = stringResource(Res.string.docs_upload_choose_hint),
            icon = EdmsIcons.Upload,
            modifier = Modifier.padding(top = EdmsTheme.spacing.xl),
        )
        ListRow(stringResource(Res.string.docs_add_upload_files), leading = { IconTile(EdmsIcons.FileUp) }, onClick = { onAction(UploadAction.PickFiles) }, titleStrong = true)
        ListRow(stringResource(Res.string.docs_add_upload_photos), leading = { IconTile(EdmsIcons.ImagePlus) }, onClick = { onAction(UploadAction.PickPhotos) }, titleStrong = true)
        ListRow(stringResource(Res.string.docs_add_scan), leading = { IconTile(EdmsIcons.ScanLine) }, onClick = { onAction(UploadAction.Scan) }, titleStrong = true)
    }
}

@Composable
private fun DestinationRow(state: UploadUiState, canChange: Boolean, onAction: (UploadAction) -> Unit) {
    EdmsCard(contentPadding = PaddingValues(EdmsTheme.spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
            IconTile(EdmsIcons.Folder)
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.docs_upload_destination), style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
                Text(state.destination.name ?: stringResource(Res.string.docs_title), style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text, maxLines = 2)
            }
            if (canChange) EdmsButton(stringResource(Res.string.docs_upload_change), { onAction(UploadAction.ChangeDestination) }, style = ButtonStyle.Text)
        }
    }
}

@Composable
private fun ReviewList(state: UploadUiState, modifier: Modifier, onAction: (UploadAction) -> Unit) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        item(key = "dest") { DestinationRow(state, canChange = true, onAction) }
        if (!state.destination.canUpload) item(key = "no-permission") {
            InfoBanner(stringResource(Res.string.docs_upload_no_permission), tone = Tone.Warning)
        }
        items(state.items, key = { it.key }) { item ->
            EdmsCard(contentPadding = PaddingValues(EdmsTheme.spacing.md)) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
                    FileIcon(FileKind.fromFileName(item.parts.fullName).toUi())
                    Column(Modifier.weight(1f)) {
                        EdmsTextField(
                            value = item.name,
                            onValueChange = { onAction(UploadAction.Rename(item.key, it)) },
                            label = stringResource(Res.string.docs_upload_file_name),
                            error = item.error?.message(),
                            trailing = extensionLabel(item.extension),
                        )
                        Text(formatFileSize(item.source.sizeBytes), style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
                    }
                    EdmsIconButton(EdmsIcons.X, stringResource(Res.string.docs_remove), { onAction(UploadAction.Remove(item.key)) })
                }
            }
        }
    }
}

@Composable
private fun ProgressList(state: UploadUiState, modifier: Modifier, onAction: (UploadAction) -> Unit) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        // Jobs from several batches may have gone to different folders; then no one folder is true.
        if (state.jobs.distinctBy { it.destination }.size == 1) item(key = "dest") { DestinationRow(state, canChange = false, onAction) }
        if (!state.hasActive) item(key = "summary") { Summary(state, onAction) }
        items(state.jobs, key = { it.id }) { JobRow(it, onAction) }
    }
}

@Composable
private fun Summary(state: UploadUiState, onAction: (UploadAction) -> Unit) {
    val done = state.done.size
    val failed = state.failed.size
    val cancelled = state.cancelled.size
    var text = pluralStringResource(Res.plurals.docs_uploaded_count, done, done)
    if (failed > 0) text = stringResource(Res.string.docs_upload_summary, text, pluralStringResource(Res.plurals.docs_upload_failed_count, failed, failed))
    if (cancelled > 0) text = stringResource(Res.string.docs_upload_summary, text, pluralStringResource(Res.plurals.docs_upload_cancelled_count, cancelled, cancelled))
    when {
        failed == 0 && cancelled == 0 -> InfoBanner(text, tone = Tone.Success, title = stringResource(Res.string.docs_upload_all_done))
        failed == 0 -> InfoBanner(text, tone = Tone.Info)
        else -> InfoBanner(
            text = text,
            tone = Tone.Warning,
            actionLabel = stringResource(Res.string.docs_upload_retry_failed),
            onAction = { onAction(UploadAction.RetryFailed) },
        )
    }
}

@Composable
private fun JobRow(job: UploadJob, onAction: (UploadAction) -> Unit) {
    EdmsCard(contentPadding = PaddingValues(EdmsTheme.spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
            FileIcon(FileKind.fromFileName(job.name).toUi())
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
                MiddleEllipsisText(job.name, Modifier.fillMaxWidth(), EdmsTheme.typography.bodyStrong)
                when (val state = job.state) {
                    is JobState.Running -> {
                        ProgressBar(state.fraction)
                        Text(stringResource(Res.string.docs_upload_percent, (state.fraction * 100).toInt(), formatFileSize(job.sizeBytes)), style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
                    }
                    is JobState.Done -> Text(stringResource(Res.string.docs_upload_uploaded), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.success.content)
                    is JobState.Failed -> Text(errorText(state.error), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.danger.content)
                    JobState.Cancelled -> Text(stringResource(Res.string.docs_upload_cancelled), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
                }
            }
            when (job.state) {
                is JobState.Running -> EdmsIconButton(EdmsIcons.X, stringResource(Res.string.docs_cancel), { onAction(UploadAction.Cancel(job.id)) })
                is JobState.Failed, JobState.Cancelled -> EdmsButton(stringResource(Res.string.docs_retry), { onAction(UploadAction.Retry(job.id)) }, style = ButtonStyle.Text, leadingIcon = EdmsIcons.RefreshCw)
                is JobState.Done -> Unit
            }
        }
    }
}

@Composable
private fun errorText(error: DataError): String =
    (error as? DataError.Unknown)?.message ?: stringResource(error.messageRes)

@Composable
private fun UploadBottomBar(state: UploadUiState, onAction: (UploadAction) -> Unit) {
    when (state.phase) {
        UploadPhase.Choosing -> Unit
        UploadPhase.Review -> BottomActionBar {
            EdmsButton(
                text = pluralStringResource(Res.plurals.docs_upload_start, state.items.size, state.items.size),
                onClick = { onAction(UploadAction.Start) },
                modifier = Modifier.weight(1f),
                enabled = state.canStart,
            )
        }
        is UploadPhase.Progress -> BottomActionBar {
            if (state.hasActive) {
                EdmsButton(stringResource(Res.string.docs_upload_cancel_all), { onAction(UploadAction.CancelAll) }, Modifier.weight(1f), style = ButtonStyle.Secondary)
            } else {
                EdmsButton(stringResource(Res.string.docs_done), { onAction(UploadAction.Finish) }, Modifier.weight(1f))
            }
        }
    }
}
