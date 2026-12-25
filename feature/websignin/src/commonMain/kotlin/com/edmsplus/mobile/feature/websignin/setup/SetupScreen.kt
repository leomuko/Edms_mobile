package com.edmsplus.mobile.feature.websignin.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCheckbox
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.aboveKeyboard
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.websignin.common.BackupCodesPanel
import com.edmsplus.mobile.feature.websignin.resources.Res
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_check_again
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_code_error_empty
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_code_error_invalid
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_code_label
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_code_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_codes_intro
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_codes_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_continue
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_done
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_enter_code_hint
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_error_biometric
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_error_cancelled
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_error_locked_out
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_error_scanner
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_instruction_intro
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_instruction_step1
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_instruction_step2
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_instruction_step3
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_instruction_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_leave_confirm
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_leave_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_leave_stay
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_leave_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_no_lock_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_no_lock_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_saved
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_scan
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_step
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_submit
import com.edmsplus.mobile.feature.websignin.resources.websignin_setup_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

private const val STEP_COUNT = 4

@Composable
internal fun SetupScreen(
    state: SetupUiState,
    onAction: (SetupAction) -> Unit,
    onScanQr: () -> Unit,
    snackbar: SnackbarHostState,
) {
    EdmsScaffold(
        topBar = { EdmsTopBar(stringResource(Res.string.websignin_setup_title), onBack = { onAction(SetupAction.BackPressed) }) },
        snackbarHost = { EdmsSnackbarHost(snackbar) },
        bottomBar = {
            BottomActionBar {
                when (state.step) {
                    SetupStep.Instruction -> EdmsButton(
                        stringResource(Res.string.websignin_setup_continue),
                        { onAction(SetupAction.Continue) },
                        Modifier.weight(1f),
                        enabled = state.hasScreenLock,
                    )
                    SetupStep.EnterCode -> EdmsButton(
                        stringResource(Res.string.websignin_setup_submit),
                        { onAction(SetupAction.SubmitCode) },
                        Modifier.weight(1f),
                        loading = state.busy,
                        enabled = state.code.isNotBlank(),
                    )
                    SetupStep.BackupCodes -> EdmsButton(
                        stringResource(Res.string.websignin_setup_done),
                        { onAction(SetupAction.Finish) },
                        Modifier.weight(1f),
                        enabled = state.savedConfirmed,
                    )
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().aboveKeyboard(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
        ) {
            StepLabel(state)
            when (state.step) {
                SetupStep.Instruction -> InstructionStep(state, onAction)
                SetupStep.EnterCode -> EnterCodeStep(state, onAction, onScanQr)
                SetupStep.BackupCodes -> BackupStep(state, onAction)
            }
        }
    }
    if (state.confirmingLeave) {
        ConfirmDialog(
            title = stringResource(Res.string.websignin_setup_leave_title),
            message = stringResource(Res.string.websignin_setup_leave_message),
            confirmLabel = stringResource(Res.string.websignin_setup_leave_confirm),
            onConfirm = { onAction(SetupAction.LeaveConfirmed) },
            onDismiss = { onAction(SetupAction.LeaveDismissed) },
            dismissLabel = stringResource(Res.string.websignin_setup_leave_stay),
            destructive = true,
        )
    }
}

@Composable
private fun StepLabel(state: SetupUiState) {
    // The lock prompt is step 3: it shows while the code is being confirmed.
    val number = when (state.step) {
        SetupStep.Instruction -> 1
        SetupStep.EnterCode -> if (state.busy) 3 else 2
        SetupStep.BackupCodes -> 4
    }
    Text(
        stringResource(Res.string.websignin_setup_step, number, STEP_COUNT),
        style = EdmsTheme.typography.label,
        color = EdmsTheme.colors.textMuted,
    )
}

@Composable
private fun Heading(text: String) {
    Text(text, style = EdmsTheme.typography.title, color = EdmsTheme.colors.text, modifier = Modifier.semantics { heading() })
}

@Composable
private fun InstructionStep(state: SetupUiState, onAction: (SetupAction) -> Unit) {
    Heading(stringResource(Res.string.websignin_setup_instruction_title))
    Text(stringResource(Res.string.websignin_setup_instruction_intro), style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted)
    NumberedLine(1, stringResource(Res.string.websignin_setup_instruction_step1))
    NumberedLine(2, stringResource(Res.string.websignin_setup_instruction_step2))
    NumberedLine(3, stringResource(Res.string.websignin_setup_instruction_step3))
    if (!state.hasScreenLock) {
        InfoBanner(
            text = stringResource(Res.string.websignin_setup_no_lock_message),
            title = stringResource(Res.string.websignin_setup_no_lock_title),
            tone = Tone.Warning,
            actionLabel = stringResource(Res.string.websignin_setup_check_again),
            onAction = { onAction(SetupAction.RecheckScreenLock) },
        )
    }
}

@Composable
private fun NumberedLine(number: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md), verticalAlignment = Alignment.Top) {
        StatusPill(number.toString(), tone = Tone.Info)
        Text(text, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun EnterCodeStep(state: SetupUiState, onAction: (SetupAction) -> Unit, onScanQr: () -> Unit) {
    Heading(stringResource(Res.string.websignin_setup_code_title))
    EdmsButton(
        stringResource(Res.string.websignin_setup_scan),
        onScanQr,
        Modifier.fillMaxWidth(),
        style = ButtonStyle.Secondary,
        leadingIcon = EdmsIcons.QrCode,
        enabled = !state.busy,
    )
    Text(stringResource(Res.string.websignin_setup_enter_code_hint), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
    EdmsTextField(
        value = state.code,
        onValueChange = { onAction(SetupAction.CodeChanged(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(Res.string.websignin_setup_code_label),
        error = state.error?.text(),
        enabled = !state.busy,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onDone = { onAction(SetupAction.SubmitCode) }),
    )
}

@Composable
private fun SetupError.text(): String = when (this) {
    SetupError.EmptyCode -> stringResource(Res.string.websignin_setup_code_error_empty)
    is SetupError.InvalidCode -> message ?: stringResource(Res.string.websignin_setup_code_error_invalid)
    SetupError.Cancelled -> stringResource(Res.string.websignin_setup_error_cancelled)
    SetupError.LockedOut -> stringResource(Res.string.websignin_setup_error_locked_out)
    SetupError.NoScreenLock -> stringResource(Res.string.websignin_setup_no_lock_message)
    SetupError.BiometricFailed -> stringResource(Res.string.websignin_setup_error_biometric)
    SetupError.ScannerUnavailable -> stringResource(Res.string.websignin_setup_error_scanner)
    is SetupError.Failed -> stringResource(error.messageRes)
}

@Composable
private fun BackupStep(state: SetupUiState, onAction: (SetupAction) -> Unit) {
    Heading(stringResource(Res.string.websignin_setup_codes_title))
    Text(stringResource(Res.string.websignin_setup_codes_intro), style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted)
    BackupCodesPanel(
        codes = state.backupCodes,
        onCopy = { onAction(SetupAction.CopyCodes) },
        onSave = { onAction(SetupAction.SaveCodes) },
    )
    EdmsCheckbox(
        checked = state.savedConfirmed,
        onCheckedChange = { onAction(SetupAction.SavedChecked(it)) },
        label = stringResource(Res.string.websignin_setup_saved),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Preview
@Composable
private fun SetupLightPreview() = EdmsTheme(darkTheme = false) {
    SetupScreen(SetupUiState(step = SetupStep.EnterCode, code = "NWH4-7QK2"), {}, {}, remember { SnackbarHostState() })
}

@Preview
@Composable
private fun SetupDarkPreview() = EdmsTheme(darkTheme = true) {
    SetupScreen(SetupUiState(step = SetupStep.EnterCode, code = "NWH4-7QK2"), {}, {}, remember { SnackbarHostState() })
}
