package com.edmsplus.mobile.feature.websignin.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.DataErrorState
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.websignin.common.BackupCodesPanel
import com.edmsplus.mobile.feature.websignin.previewBackupCodes
import com.edmsplus.mobile.feature.websignin.resources.Res
import com.edmsplus.mobile.feature.websignin.resources.websignin_backup_check_again
import com.edmsplus.mobile.feature.websignin.resources.websignin_backup_intro
import com.edmsplus.mobile.feature.websignin.resources.websignin_backup_locked_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_backup_no_lock_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_backup_no_lock_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_backup_reveal
import com.edmsplus.mobile.feature.websignin.resources.websignin_backup_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun BackupCodesScreen(
    state: BackupCodesUiState,
    onAction: (BackupCodesAction) -> Unit,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
) {
    val spacing = EdmsTheme.spacing
    EdmsScaffold(
        topBar = { EdmsTopBar(stringResource(Res.string.websignin_backup_title), onBack = onBack) },
        snackbarHost = { EdmsSnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            when (state) {
                is BackupCodesUiState.Locked -> Locked(state, onAction)
                BackupCodesUiState.Loading -> ListSkeleton()
                is BackupCodesUiState.Failed -> DataErrorState(state.error, onRetry = { onAction(BackupCodesAction.Retry) })
                is BackupCodesUiState.Showing -> {
                    Text(stringResource(Res.string.websignin_backup_intro), style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted)
                    BackupCodesPanel(state.codes, onCopy = { onAction(BackupCodesAction.Copy) }, onSave = { onAction(BackupCodesAction.Save) })
                }
            }
        }
    }
}

@Composable
private fun Locked(state: BackupCodesUiState.Locked, onAction: (BackupCodesAction) -> Unit) {
    Text(stringResource(Res.string.websignin_backup_locked_message), style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted)
    if (state.hasScreenLock) {
        EdmsButton(
            stringResource(Res.string.websignin_backup_reveal),
            { onAction(BackupCodesAction.Reveal) },
            Modifier.fillMaxWidth(),
            loading = state.checking,
            leadingIcon = EdmsIcons.Fingerprint,
        )
    } else {
        InfoBanner(
            text = stringResource(Res.string.websignin_backup_no_lock_message),
            title = stringResource(Res.string.websignin_backup_no_lock_title),
            tone = Tone.Warning,
            actionLabel = stringResource(Res.string.websignin_backup_check_again),
            onAction = { onAction(BackupCodesAction.RecheckScreenLock) },
        )
    }
}

@Preview
@Composable
private fun BackupCodesLightPreview() = EdmsTheme(darkTheme = false) {
    BackupCodesScreen(BackupCodesUiState.Showing(previewBackupCodes), {}, {}, remember { SnackbarHostState() })
}

@Preview
@Composable
private fun BackupCodesDarkPreview() = EdmsTheme(darkTheme = true) {
    BackupCodesScreen(BackupCodesUiState.Showing(previewBackupCodes), {}, {}, remember { SnackbarHostState() })
}
