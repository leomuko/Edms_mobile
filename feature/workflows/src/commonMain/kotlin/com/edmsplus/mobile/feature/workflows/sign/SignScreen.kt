package com.edmsplus.mobile.feature.workflows.sign

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.DataErrorState
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.ErrorState
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.ProgressBar
import com.edmsplus.mobile.core.designsystem.components.SkeletonBox
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_button
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_confirm_message
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_confirm_message_once
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_confirm_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_document_of
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_document_failed_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_document_offline
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_document_other
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_document_password
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_document_unreadable
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_done_button
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_done_message
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_done_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_failure_conflict
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_failure_dismiss
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_failure_forbidden
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_failure_not_confirmed
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_failure_offline
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_failure_other
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_failure_placement
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_failure_signature
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_hint_adjust
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_hint_place
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_need_signature_button
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_need_signature_message
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_need_signature_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_nothing_message
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_nothing_title
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_signing
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_title
import org.jetbrains.compose.resources.stringResource

@Composable
fun SignScreen(
    state: SignUiState,
    onAction: (SignAction) -> Unit,
    onBack: () -> Unit,
    onCreateSignature: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(title = stringResource(Res.string.wf_sign_title), onBack = onBack, subtitle = state.subtitle()) },
        bottomBar = {
            if (state.setup == SignSetup.Ready && state.phase != SignPhase.Finished && state.signature is SignatureState.Ready) {
                SignBar(state, onAction)
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            SignBody(state, onAction, onBack, onCreateSignature)
            if (state.phase == SignPhase.Signing) SigningOverlay(state)
        }
    }
    if (state.phase == SignPhase.Confirming) {
        ConfirmDialog(
            title = stringResource(Res.string.wf_sign_confirm_title),
            message = stringResource(
                if (state.isOneTime) Res.string.wf_sign_confirm_message_once else Res.string.wf_sign_confirm_message,
                state.current?.name.orEmpty(),
                state.signerName,
            ),
            confirmLabel = stringResource(Res.string.wf_sign_button),
            onConfirm = { onAction(SignAction.ConfirmSign) },
            onDismiss = { onAction(SignAction.DismissConfirm) },
        )
    }
}

@Composable
private fun SignUiState.subtitle(): String? {
    val name = current?.name ?: return null
    return if (targets.size > 1) "${stringResource(Res.string.wf_sign_document_of, index + 1, targets.size)} · $name" else name
}

@Composable
private fun SignBody(state: SignUiState, onAction: (SignAction) -> Unit, onBack: () -> Unit, onCreateSignature: () -> Unit) {
    when (val setup = state.setup) {
        SignSetup.Loading -> DetailSkeleton()
        is SignSetup.Failed -> DataErrorState(setup.error, onRetry = { onAction(SignAction.Retry) })
        SignSetup.NothingToSign -> EmptyState(
            title = stringResource(Res.string.wf_sign_nothing_title),
            message = stringResource(Res.string.wf_sign_nothing_message),
            icon = EdmsIcons.FileCheck,
            actionLabel = stringResource(Res.string.wf_sign_done_button),
            onAction = onBack,
        )
        SignSetup.Ready -> when {
            state.phase == SignPhase.Finished -> EmptyState(
                title = stringResource(Res.string.wf_sign_done_title),
                message = stringResource(Res.string.wf_sign_done_message),
                icon = EdmsIcons.CircleCheck,
                actionLabel = stringResource(Res.string.wf_sign_done_button),
                onAction = onBack,
            )
            state.signature == SignatureState.Missing -> EmptyState(
                title = stringResource(Res.string.wf_sign_need_signature_title),
                message = stringResource(Res.string.wf_sign_need_signature_message),
                icon = EdmsIcons.Signature,
                actionLabel = stringResource(Res.string.wf_sign_need_signature_button),
                onAction = onCreateSignature,
            )
            state.signature is SignatureState.Failed -> DataErrorState(state.signature.error, onRetry = { onAction(SignAction.Retry) })
            state.signature == SignatureState.Loading -> DetailSkeleton()
            else -> Editor(state, onAction, onBack)
        }
    }
}

@Composable
private fun Editor(state: SignUiState, onAction: (SignAction) -> Unit, onBack: () -> Unit) {
    val artwork = (state.signature as SignatureState.Ready).artwork
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        state.failure?.let { failure ->
            val leaves = failure == SignFailure.Conflict || failure == SignFailure.Forbidden
            InfoBanner(
                text = stringResource(failure.messageRes()),
                tone = if (leaves) Tone.Danger else Tone.Warning,
                actionLabel = stringResource(if (leaves) Res.string.wf_sign_done_button else Res.string.wf_sign_failure_dismiss),
                onAction = if (leaves) onBack else { { onAction(SignAction.DismissFailure) } },
            )
        }
        Text(
            stringResource(if (state.box == null) Res.string.wf_sign_hint_place else Res.string.wf_sign_hint_adjust),
            style = EdmsTheme.typography.bodySmall,
            color = EdmsTheme.colors.textMuted,
        )
        when (val document = state.document) {
            SignDocumentState.Loading -> SkeletonBox(Modifier.fillMaxWidth().padding(vertical = EdmsTheme.spacing.xl))
            is SignDocumentState.Failed -> ErrorState(
                title = stringResource(Res.string.wf_sign_document_failed_title),
                message = stringResource(document.reason.messageRes()),
                onRetry = document.reason.retryable().let { if (it) ({ onAction(SignAction.Retry) }) else null },
            )
            is SignDocumentState.Ready -> {
                PdfPageEditor(
                    pdf = document.pdf,
                    page = state.page,
                    pageAspect = state.pageAspect,
                    box = state.box,
                    artwork = artwork,
                    options = state.options,
                    signerName = state.signerName,
                    onPlaceAt = { x, y -> onAction(SignAction.PlaceAt(x, y)) },
                    onDrag = { dx, dy -> onAction(SignAction.Dragged(dx, dy)) },
                    onResize = { onAction(SignAction.Resized(it)) },
                )
                PageSwitcher(state.page, state.pageCount, { onAction(SignAction.PageSelected(it)) })
                PlacementControls(canShrink = state.canShrink, canGrow = state.canGrow, onAction = onAction)
                SignOptionsRows(state, onAction)
            }
        }
    }
}

@Composable
private fun SignBar(state: SignUiState, onAction: (SignAction) -> Unit) {
    val title = stringResource(Res.string.wf_sign_confirm_title)
    val subtitle = state.current?.name
    BottomActionBar {
        EdmsButton(
            text = stringResource(Res.string.wf_sign_button),
            onClick = { onAction(SignAction.SignClicked(ConfirmPrompt(title, subtitle))) },
            modifier = Modifier.weight(1f),
            enabled = state.canSign,
            leadingIcon = EdmsIcons.Signature,
        )
    }
}

/** Blocks the page while the request runs, so nothing can move and nothing is sent twice. */
@Composable
private fun SigningOverlay(state: SignUiState) {
    Box(
        Modifier
            .fillMaxSize()
            .background(EdmsTheme.colors.scrim)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(EdmsTheme.spacing.xl).background(EdmsTheme.colors.surface, EdmsTheme.shapes.tile).padding(EdmsTheme.spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
        ) {
            Text(
                stringResource(Res.string.wf_sign_signing, state.index + 1, state.targets.size),
                style = EdmsTheme.typography.bodyStrong,
                color = EdmsTheme.colors.text,
                textAlign = TextAlign.Center,
            )
            ProgressBar(progress = null)
        }
    }
}

private fun SignFailure.messageRes() = when (this) {
    SignFailure.Conflict -> Res.string.wf_sign_failure_conflict
    SignFailure.Forbidden -> Res.string.wf_sign_failure_forbidden
    SignFailure.Offline -> Res.string.wf_sign_failure_offline
    SignFailure.SignatureMissing -> Res.string.wf_sign_failure_signature
    SignFailure.BadPlacement -> Res.string.wf_sign_failure_placement
    SignFailure.NotConfirmed -> Res.string.wf_sign_failure_not_confirmed
    SignFailure.Other -> Res.string.wf_sign_failure_other
}

private fun SignDocumentState.Failed.Reason.messageRes() = when (this) {
    SignDocumentState.Failed.Reason.Offline -> Res.string.wf_sign_document_offline
    SignDocumentState.Failed.Reason.Unreadable -> Res.string.wf_sign_document_unreadable
    SignDocumentState.Failed.Reason.PasswordProtected -> Res.string.wf_sign_document_password
    SignDocumentState.Failed.Reason.Other -> Res.string.wf_sign_document_other
}

private fun SignDocumentState.Failed.Reason.retryable() =
    this == SignDocumentState.Failed.Reason.Offline || this == SignDocumentState.Failed.Reason.Other
