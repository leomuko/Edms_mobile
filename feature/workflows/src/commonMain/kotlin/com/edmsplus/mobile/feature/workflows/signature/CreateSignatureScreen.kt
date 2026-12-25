package com.edmsplus.mobile.feature.workflows.signature

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.DataErrorState
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.SegmentedTab
import com.edmsplus.mobile.core.designsystem.components.SegmentedTabs
import com.edmsplus.mobile.core.designsystem.components.SignaturePad
import com.edmsplus.mobile.core.designsystem.components.SignaturePadDefaults
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.aboveKeyboard
import com.edmsplus.mobile.core.ui.SignatureArtworkView
import com.edmsplus.mobile.core.ui.SignatureImage
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_create_change_image
import com.edmsplus.mobile.feature.workflows.resources.wf_create_choose_image
import com.edmsplus.mobile.feature.workflows.resources.wf_create_code_error
import com.edmsplus.mobile.feature.workflows.resources.wf_create_code_label
import com.edmsplus.mobile.feature.workflows.resources.wf_create_code_message
import com.edmsplus.mobile.feature.workflows.resources.wf_create_code_resend
import com.edmsplus.mobile.feature.workflows.resources.wf_create_code_send
import com.edmsplus.mobile.feature.workflows.resources.wf_create_code_sent
import com.edmsplus.mobile.feature.workflows.resources.wf_create_code_title
import com.edmsplus.mobile.feature.workflows.resources.wf_create_current
import com.edmsplus.mobile.feature.workflows.resources.wf_create_draw
import com.edmsplus.mobile.feature.workflows.resources.wf_create_draw_hint
import com.edmsplus.mobile.feature.workflows.resources.wf_create_empty_error
import com.edmsplus.mobile.feature.workflows.resources.wf_create_failure_offline
import com.edmsplus.mobile.feature.workflows.resources.wf_create_failure_other
import com.edmsplus.mobile.feature.workflows.resources.wf_create_image_not_image
import com.edmsplus.mobile.feature.workflows.resources.wf_create_image_preview
import com.edmsplus.mobile.feature.workflows.resources.wf_create_image_too_large
import com.edmsplus.mobile.feature.workflows.resources.wf_create_image_unreadable
import com.edmsplus.mobile.feature.workflows.resources.wf_create_returning_hint
import com.edmsplus.mobile.feature.workflows.resources.wf_create_save
import com.edmsplus.mobile.feature.workflows.resources.wf_create_title
import com.edmsplus.mobile.feature.workflows.resources.wf_create_upload
import com.edmsplus.mobile.feature.workflows.resources.wf_create_upload_hint
import com.edmsplus.mobile.feature.workflows.resources.wf_create_use_once
import org.jetbrains.compose.resources.stringResource

@Composable
fun CreateSignatureScreen(
    state: CreateSignatureUiState,
    returnToSigning: Boolean,
    onAction: (CreateSignatureAction) -> Unit,
    onChooseImage: () -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(title = stringResource(Res.string.wf_create_title), onBack = onBack) },
        bottomBar = {
            if (state.saved is LoadState.Content) {
                BottomActionBar {
                    if (returnToSigning) {
                        EdmsButton(
                            stringResource(Res.string.wf_create_use_once),
                            onClick = { onAction(CreateSignatureAction.UseOnce) },
                            style = ButtonStyle.Secondary,
                            enabled = state.canUseOnce,
                        )
                    }
                    EdmsButton(
                        stringResource(Res.string.wf_create_save),
                        onClick = { onAction(CreateSignatureAction.Save) },
                        modifier = Modifier.weight(1f),
                        enabled = state.canSave,
                        loading = state.saving,
                    )
                }
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        when (val saved = state.saved) {
            LoadState.Loading -> DetailSkeleton(Modifier.padding(padding))
            is LoadState.Failed -> DataErrorState(saved.error, { onAction(CreateSignatureAction.Retry) }, Modifier.padding(padding))
            is LoadState.Content -> Form(state, returnToSigning, onAction, onChooseImage, Modifier.aboveKeyboard(padding))
        }
    }
}

@Composable
private fun Form(
    state: CreateSignatureUiState,
    returnToSigning: Boolean,
    onAction: (CreateSignatureAction) -> Unit,
    onChooseImage: () -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
    ) {
        if (returnToSigning) InfoBanner(stringResource(Res.string.wf_create_returning_hint))
        (state.failure)?.let {
            InfoBanner(
                stringResource(if (it == SaveFailure.Offline) Res.string.wf_create_failure_offline else Res.string.wf_create_failure_other),
                tone = Tone.Warning,
            )
        }
        SegmentedTabs(
            tabs = listOf(SegmentedTab(stringResource(Res.string.wf_create_draw)), SegmentedTab(stringResource(Res.string.wf_create_upload))),
            selectedIndex = state.mode.ordinal,
            onSelect = { onAction(CreateSignatureAction.ModeChanged(SignatureMode.entries[it])) },
        )
        when (state.mode) {
            SignatureMode.Draw -> DrawSection(state, onAction)
            SignatureMode.Upload -> UploadSection(state, onAction, onChooseImage)
        }
        if (state.signatureEmpty) {
            Text(stringResource(Res.string.wf_create_empty_error), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.tone(Tone.Danger).content)
        }
        val current = (state.saved as? LoadState.Content)?.value
        if (current != null) {
            Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                SectionHeader(stringResource(Res.string.wf_create_current), Modifier.padding(0.dp))
                SignatureFrame { SignatureArtworkView(current.artwork, Modifier.fillMaxSize()) }
            }
            CodeSection(state, onAction)
        }
    }
}

@Composable
private fun DrawSection(state: CreateSignatureUiState, onAction: (CreateSignatureAction) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
        Text(stringResource(Res.string.wf_create_draw_hint), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
        SignaturePad(state.strokes, { onAction(CreateSignatureAction.StrokesChanged(it)) }, enabled = !state.saving)
    }
}

@Composable
private fun UploadSection(state: CreateSignatureUiState, onAction: (CreateSignatureAction) -> Unit, onChooseImage: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
        Text(stringResource(Res.string.wf_create_upload_hint), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
        state.image?.let { image ->
            SignatureFrame { SignatureImage(image, Modifier.fillMaxSize(), stringResource(Res.string.wf_create_image_preview)) }
        }
        state.imageProblem?.let {
            Text(stringResource(it.messageRes()), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.tone(Tone.Danger).content)
        }
        EdmsButton(
            stringResource(if (state.image == null) Res.string.wf_create_choose_image else Res.string.wf_create_change_image),
            onClick = onChooseImage,
            modifier = Modifier.fillMaxWidth(),
            style = ButtonStyle.Secondary,
            leadingIcon = EdmsIcons.ImagePlus,
            enabled = !state.saving,
        )
    }
}

/** Replacing a saved signature needs the code we email, which the API asks for. */
@Composable
private fun CodeSection(state: CreateSignatureUiState, onAction: (CreateSignatureAction) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
        SectionHeader(stringResource(Res.string.wf_create_code_title))
        Text(stringResource(Res.string.wf_create_code_message), style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)
        EdmsButton(
            stringResource(if (state.codeSent) Res.string.wf_create_code_resend else Res.string.wf_create_code_send),
            onClick = { onAction(CreateSignatureAction.RequestCode) },
            style = ButtonStyle.Secondary,
            loading = state.codeSending,
            leadingIcon = EdmsIcons.Mail,
        )
        if (state.codeSent) {
            Text(stringResource(Res.string.wf_create_code_sent), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.tone(Tone.Success).content)
        }
        EdmsTextField(
            value = state.code,
            onValueChange = { onAction(CreateSignatureAction.CodeChanged(it)) },
            label = stringResource(Res.string.wf_create_code_label),
            error = if (state.codeError) stringResource(Res.string.wf_create_code_error) else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            enabled = !state.saving,
        )
    }
}

/** A white 3:1 box like the signature pad, so a saved signature looks the way it will on paper. */
@Composable
private fun SignatureFrame(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(SignaturePadDefaults.AspectRatio)
            .clip(EdmsTheme.shapes.medium)
            .background(SignaturePadDefaults.Paper)
            .border(1.dp, EdmsTheme.colors.border, EdmsTheme.shapes.medium),
        contentAlignment = Alignment.Center,
    ) { content() }
}

private fun ImageProblem.messageRes() = when (this) {
    ImageProblem.NotAnImage -> Res.string.wf_create_image_not_image
    ImageProblem.TooLarge -> Res.string.wf_create_image_too_large
    ImageProblem.Unreadable -> Res.string.wf_create_image_unreadable
}
