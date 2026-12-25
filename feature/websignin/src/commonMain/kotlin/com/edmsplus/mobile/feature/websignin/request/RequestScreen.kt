package com.edmsplus.mobile.feature.websignin.request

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.CountdownRing
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.ErrorState
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.LabelValue
import com.edmsplus.mobile.core.domain.websignin.WebSignInRequest
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.websignin.previewActiveRequest
import com.edmsplus.mobile.feature.websignin.request.components.NumberField
import com.edmsplus.mobile.feature.websignin.resources.Res
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_approve
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_browser
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_check_again
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_countdown
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_deny_report
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_deny_sheet_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_deny_sheet_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_ip
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_just_deny
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_load_failed
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_location
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_no_lock_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_no_lock_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_not_me
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_notice_biometric
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_notice_cancelled
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_notice_locked_out
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_notice_wrong
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_number_label
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_os
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_question
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_seconds
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_time
import com.edmsplus.mobile.feature.websignin.resources.websignin_request_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

private const val LOW_SECONDS = 10

@Composable
internal fun RequestScreen(
    state: RequestUiState,
    onAction: (RequestAction) -> Unit,
    onBack: () -> Unit,
    onChangePassword: () -> Unit,
    snackbar: SnackbarHostState,
) {
    val active = state as? RequestUiState.Active
    EdmsScaffold(
        topBar = { EdmsTopBar(stringResource(Res.string.websignin_request_title), onBack = onBack) },
        snackbarHost = { EdmsSnackbarHost(snackbar) },
        bottomBar = {
            if (active != null) {
                BottomActionBar {
                    EdmsButton(
                        stringResource(Res.string.websignin_request_approve),
                        { onAction(RequestAction.Approve) },
                        Modifier.weight(1f),
                        enabled = active.canApprove,
                        loading = active.phase == RequestPhase.Approving,
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                RequestUiState.Loading -> DetailSkeleton(Modifier.padding(EdmsTheme.spacing.lg))
                is RequestUiState.Failed -> ErrorState(
                    title = stringResource(Res.string.websignin_request_load_failed),
                    message = stringResource(state.error.messageRes),
                )
                is RequestUiState.Active -> ActiveContent(state, onAction)
                is RequestUiState.Ended -> EndedContent(state, onChangePassword, onBack)
            }
        }
    }
    if (active != null && active.choosingDeny) {
        EdmsBottomSheet(
            onDismiss = { onAction(RequestAction.NotMeDismissed) },
            title = stringResource(Res.string.websignin_request_deny_sheet_title),
        ) {
            Text(
                stringResource(Res.string.websignin_request_deny_sheet_message),
                style = EdmsTheme.typography.body,
                color = EdmsTheme.colors.textMuted,
                modifier = Modifier.padding(bottom = EdmsTheme.spacing.lg),
            )
            Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                EdmsButton(stringResource(Res.string.websignin_request_just_deny), { onAction(RequestAction.JustDeny) }, Modifier.fillMaxWidth(), style = ButtonStyle.Secondary)
                EdmsButton(stringResource(Res.string.websignin_request_deny_report), { onAction(RequestAction.DenyAndReport) }, Modifier.fillMaxWidth(), style = ButtonStyle.Danger)
            }
        }
    }
}

@Composable
private fun ActiveContent(state: RequestUiState.Active, onAction: (RequestAction) -> Unit) {
    val spacing = EdmsTheme.spacing
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = spacing.lg, vertical = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Countdown(state)
        Text(
            stringResource(Res.string.websignin_request_question),
            style = EdmsTheme.typography.title,
            color = EdmsTheme.colors.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        RequestDetails(state.request)
        if (!state.hasScreenLock) {
            InfoBanner(
                text = stringResource(Res.string.websignin_request_no_lock_message),
                title = stringResource(Res.string.websignin_request_no_lock_title),
                tone = Tone.Warning,
                actionLabel = stringResource(Res.string.websignin_request_check_again),
                onAction = { onAction(RequestAction.RecheckScreenLock) },
            )
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Text(stringResource(Res.string.websignin_request_number_label), style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text)
            NumberField(
                value = state.digits,
                onValueChange = { onAction(RequestAction.DigitsChanged(it)) },
                label = stringResource(Res.string.websignin_request_number_label),
                enabled = state.phase == RequestPhase.Idle,
                onDone = { if (state.canApprove) onAction(RequestAction.Approve) },
            )
            state.notice?.let { Notice(it) }
        }
        EdmsButton(
            stringResource(Res.string.websignin_request_not_me),
            { onAction(RequestAction.NotMeClicked) },
            Modifier.fillMaxWidth(),
            style = ButtonStyle.Text,
            enabled = state.phase == RequestPhase.Idle,
        )
    }
}

@Composable
private fun Countdown(state: RequestUiState.Active) {
    val low = state.secondsLeft <= LOW_SECONDS
    val spoken = pluralStringResource(Res.plurals.websignin_request_countdown, state.secondsLeft, state.secondsLeft)
    CountdownRing(
        fraction = state.fraction,
        size = 96.dp,
        color = if (low) EdmsTheme.colors.dangerSolid else EdmsTheme.colors.primary,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = spoken },
    ) {
        Text(
            stringResource(Res.string.websignin_request_seconds, state.secondsLeft),
            style = EdmsTheme.typography.heading,
            color = if (low) EdmsTheme.colors.danger.content else EdmsTheme.colors.text,
        )
    }
}

@Composable
private fun RequestDetails(request: WebSignInRequest) {
    EdmsCard(Modifier.fillMaxWidth()) {
        LabelValue(stringResource(Res.string.websignin_request_browser), request.browser, Modifier.padding(vertical = EdmsTheme.spacing.sm))
        EdmsDivider()
        LabelValue(stringResource(Res.string.websignin_request_os), request.os, Modifier.padding(vertical = EdmsTheme.spacing.sm))
        EdmsDivider()
        LabelValue(stringResource(Res.string.websignin_request_location), request.location, Modifier.padding(vertical = EdmsTheme.spacing.sm))
        EdmsDivider()
        LabelValue(stringResource(Res.string.websignin_request_ip), request.ip, Modifier.padding(vertical = EdmsTheme.spacing.sm))
        EdmsDivider()
        LabelValue(stringResource(Res.string.websignin_request_time), DateText.time(request.requestedAt), Modifier.padding(vertical = EdmsTheme.spacing.sm))
    }
}

@Composable
private fun Notice(notice: RequestNotice) {
    val text = when (notice) {
        is RequestNotice.WrongNumber -> pluralStringResource(Res.plurals.websignin_request_notice_wrong, notice.attemptsLeft, notice.attemptsLeft)
        RequestNotice.BiometricCancelled -> stringResource(Res.string.websignin_request_notice_cancelled)
        RequestNotice.LockedOut -> stringResource(Res.string.websignin_request_notice_locked_out)
        RequestNotice.NoScreenLock -> stringResource(Res.string.websignin_request_no_lock_message)
        RequestNotice.BiometricFailed -> stringResource(Res.string.websignin_request_notice_biometric)
        is RequestNotice.Failed -> stringResource(notice.error.messageRes)
    }
    InfoBanner(
        text = text,
        tone = if (notice == RequestNotice.BiometricCancelled) Tone.Info else Tone.Danger,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Preview
@Composable
private fun RequestLightPreview() = EdmsTheme(darkTheme = false) {
    RequestScreen(previewActiveRequest, {}, {}, {}, remember { SnackbarHostState() })
}

@Preview
@Composable
private fun RequestDarkPreview() = EdmsTheme(darkTheme = true) {
    RequestScreen(previewActiveRequest, {}, {}, {}, remember { SnackbarHostState() })
}
