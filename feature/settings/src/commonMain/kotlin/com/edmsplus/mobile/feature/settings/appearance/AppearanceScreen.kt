package com.edmsplus.mobile.feature.settings.appearance

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsRadioRow
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.domain.profile.AppTheme
import com.edmsplus.mobile.feature.settings.resources.Res
import com.edmsplus.mobile.feature.settings.resources.appearance_dark
import com.edmsplus.mobile.feature.settings.resources.appearance_light
import com.edmsplus.mobile.feature.settings.resources.appearance_note
import com.edmsplus.mobile.feature.settings.resources.appearance_system
import com.edmsplus.mobile.feature.settings.resources.appearance_system_subtitle
import com.edmsplus.mobile.feature.settings.resources.appearance_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun AppearanceScreen(state: AppearanceUiState, onAction: (AppearanceAction) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(stringResource(Res.string.appearance_title), onBack = onBack) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Column(Modifier.selectableGroup()) {
                EdmsRadioRow(
                    stringResource(Res.string.appearance_system),
                    state.theme == AppTheme.SYSTEM,
                    onClick = { onAction(AppearanceAction.Select(AppTheme.SYSTEM)) },
                    subtitle = stringResource(Res.string.appearance_system_subtitle),
                )
                EdmsRadioRow(
                    stringResource(Res.string.appearance_light),
                    state.theme == AppTheme.LIGHT,
                    onClick = { onAction(AppearanceAction.Select(AppTheme.LIGHT)) },
                )
                EdmsRadioRow(
                    stringResource(Res.string.appearance_dark),
                    state.theme == AppTheme.DARK,
                    onClick = { onAction(AppearanceAction.Select(AppTheme.DARK)) },
                )
            }
            Text(
                stringResource(Res.string.appearance_note),
                modifier = Modifier.padding(EdmsTheme.spacing.lg),
                style = EdmsTheme.typography.bodySmall,
                color = EdmsTheme.colors.textMuted,
            )
        }
    }
}

@Preview
@Composable
private fun AppearanceLightPreview() = EdmsTheme(darkTheme = false) {
    AppearanceScreen(AppearanceUiState(), {}, {})
}

@Preview
@Composable
private fun AppearanceDarkPreview() = EdmsTheme(darkTheme = true) {
    AppearanceScreen(AppearanceUiState(), {}, {})
}
