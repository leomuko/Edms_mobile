package com.edmsplus.mobile.feature.settings.signature

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.draw.clip
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.CardSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.SignaturePadDefaults
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.profile.SavedSignature
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.SignatureArtworkView
import com.edmsplus.mobile.feature.settings.previewSignature
import com.edmsplus.mobile.feature.settings.resources.Res
import com.edmsplus.mobile.feature.settings.resources.signature_create
import com.edmsplus.mobile.feature.settings.resources.signature_empty_message
import com.edmsplus.mobile.feature.settings.resources.signature_empty_title
import com.edmsplus.mobile.feature.settings.resources.signature_preview
import com.edmsplus.mobile.feature.settings.resources.signature_replace
import com.edmsplus.mobile.feature.settings.resources.signature_replace_note
import com.edmsplus.mobile.feature.settings.resources.signature_title
import com.edmsplus.mobile.feature.settings.resources.signature_updated
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun SignatureScreen(
    state: SignatureUiState,
    onAction: (SignatureAction) -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(stringResource(Res.string.signature_title), onBack = onBack) },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        StateHost(
            state = state.saved,
            onRetry = { onAction(SignatureAction.Retry) },
            modifier = Modifier.padding(padding).fillMaxSize(),
            skeleton = { CardSkeleton(Modifier.padding(EdmsTheme.spacing.lg)) },
            emptyWhen = { it == null },
            empty = {
                EmptyState(
                    title = stringResource(Res.string.signature_empty_title),
                    message = stringResource(Res.string.signature_empty_message),
                    icon = EdmsIcons.Signature,
                    actionLabel = stringResource(Res.string.signature_create),
                    onAction = { onAction(SignatureAction.OpenEditor) },
                )
            },
        ) { saved ->
            if (saved != null) SavedSignatureContent(saved, onAction)
        }
    }
}

@Composable
private fun SavedSignatureContent(saved: SavedSignature, onAction: (SignatureAction) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
    ) {
        EdmsCard {
            Text(stringResource(Res.string.signature_preview), style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
            // A signature is dark ink, so it sits on white paper in both themes.
            Box(
                Modifier.fillMaxWidth()
                    .padding(vertical = EdmsTheme.spacing.sm)
                    .clip(EdmsTheme.shapes.small)
                    .background(SignaturePadDefaults.Paper)
                    .padding(EdmsTheme.spacing.sm),
            ) {
                SignatureArtworkView(
                    artwork = saved.artwork,
                    modifier = Modifier.fillMaxWidth().aspectRatio(SignaturePadDefaults.AspectRatio),
                    contentDescription = stringResource(Res.string.signature_preview),
                )
            }
            Text(
                stringResource(Res.string.signature_updated, DateText.date(saved.updatedAt)),
                style = EdmsTheme.typography.bodySmall,
                color = EdmsTheme.colors.textMuted,
            )
        }
        Text(stringResource(Res.string.signature_replace_note), style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted)
        EdmsButton(
            text = stringResource(Res.string.signature_replace),
            onClick = { onAction(SignatureAction.OpenEditor) },
            modifier = Modifier.fillMaxWidth(),
            style = ButtonStyle.Primary,
            leadingIcon = EdmsIcons.PenLine,
        )
    }
}

@Preview
@Composable
private fun SignatureLightPreview() = EdmsTheme(darkTheme = false) {
    SignatureScreen(SignatureUiState(LoadState.Content(previewSignature)), {}, {}, remember { SnackbarHostState() })
}

@Preview
@Composable
private fun SignatureDarkPreview() = EdmsTheme(darkTheme = true) {
    SignatureScreen(SignatureUiState(LoadState.Content(previewSignature)), {}, {}, remember { SnackbarHostState() })
}
