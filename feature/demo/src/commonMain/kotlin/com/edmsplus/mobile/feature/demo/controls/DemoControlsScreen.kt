package com.edmsplus.mobile.feature.demo.controls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.datafake.Scenario
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.catalog.ComponentCatalog
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsRadioRow
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.feature.demo.resources.Res
import com.edmsplus.mobile.feature.demo.resources.demo_catalog
import com.edmsplus.mobile.feature.demo.resources.demo_catalog_hint
import com.edmsplus.mobile.feature.demo.resources.demo_clear_signature
import com.edmsplus.mobile.feature.demo.resources.demo_clear_signature_hint
import com.edmsplus.mobile.feature.demo.resources.demo_intro
import com.edmsplus.mobile.feature.demo.resources.demo_notification
import com.edmsplus.mobile.feature.demo.resources.demo_notification_hint
import com.edmsplus.mobile.feature.demo.resources.demo_reset
import com.edmsplus.mobile.feature.demo.resources.demo_reset_confirm_action
import com.edmsplus.mobile.feature.demo.resources.demo_reset_confirm_message
import com.edmsplus.mobile.feature.demo.resources.demo_reset_confirm_title
import com.edmsplus.mobile.feature.demo.resources.demo_reset_hint
import com.edmsplus.mobile.feature.demo.resources.demo_scenario_empty
import com.edmsplus.mobile.feature.demo.resources.demo_scenario_empty_hint
import com.edmsplus.mobile.feature.demo.resources.demo_scenario_error
import com.edmsplus.mobile.feature.demo.resources.demo_scenario_error_hint
import com.edmsplus.mobile.feature.demo.resources.demo_scenario_no_permission
import com.edmsplus.mobile.feature.demo.resources.demo_scenario_no_permission_hint
import com.edmsplus.mobile.feature.demo.resources.demo_scenario_normal
import com.edmsplus.mobile.feature.demo.resources.demo_scenario_normal_hint
import com.edmsplus.mobile.feature.demo.resources.demo_scenario_slow
import com.edmsplus.mobile.feature.demo.resources.demo_scenario_slow_hint
import com.edmsplus.mobile.feature.demo.resources.demo_section_data
import com.edmsplus.mobile.feature.demo.resources.demo_section_design
import com.edmsplus.mobile.feature.demo.resources.demo_section_scenario
import com.edmsplus.mobile.feature.demo.resources.demo_section_simulate
import com.edmsplus.mobile.feature.demo.resources.demo_title
import com.edmsplus.mobile.feature.demo.resources.demo_web_sign_in
import com.edmsplus.mobile.feature.demo.resources.demo_web_sign_in_hint
import com.edmsplus.mobile.feature.demo.resources.demo_web_sign_in_number
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DemoControlsScreen(
    state: DemoControlsUiState,
    snackbar: SnackbarHostState,
    onAction: (DemoControlsAction) -> Unit,
    onOpenCatalog: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    val spacing = EdmsTheme.spacing

    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(title = stringResource(Res.string.demo_title), onBack = onBack) },
        snackbarHost = { EdmsSnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = spacing.lg,
                end = spacing.lg,
                top = padding.calculateTopPadding() + spacing.md,
                bottom = padding.calculateBottomPadding() + spacing.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            item { InfoBanner(text = stringResource(Res.string.demo_intro)) }

            item { SectionHeader(stringResource(Res.string.demo_section_scenario)) }
            item {
                EdmsCard(contentPadding = PaddingValues(4.dp)) {
                    Column(Modifier.selectableGroup()) {
                        Scenario.entries.forEach { scenario ->
                            EdmsRadioRow(
                                title = stringResource(scenario.title()),
                                subtitle = stringResource(scenario.hint()),
                                selected = scenario == state.scenario,
                                onClick = { onAction(DemoControlsAction.ChooseScenario(scenario)) },
                            )
                        }
                    }
                }
            }

            item { SectionHeader(stringResource(Res.string.demo_section_simulate)) }
            item {
                ActionCard(
                    title = stringResource(Res.string.demo_web_sign_in),
                    hint = stringResource(Res.string.demo_web_sign_in_hint),
                    onClick = { onAction(DemoControlsAction.SimulateWebSignIn) },
                ) {
                    state.webSignInNumber?.let { number ->
                        Text(
                            text = stringResource(Res.string.demo_web_sign_in_number, number),
                            style = EdmsTheme.typography.bodyStrong,
                            color = EdmsTheme.colors.text,
                            modifier = Modifier.padding(top = spacing.sm),
                        )
                    }
                }
            }
            item {
                ActionCard(
                    title = stringResource(Res.string.demo_notification),
                    hint = stringResource(Res.string.demo_notification_hint),
                    onClick = { onAction(DemoControlsAction.SimulateNotification) },
                )
            }

            item { SectionHeader(stringResource(Res.string.demo_section_data)) }
            item {
                ActionCard(
                    title = stringResource(Res.string.demo_clear_signature),
                    hint = stringResource(Res.string.demo_clear_signature_hint),
                    onClick = { onAction(DemoControlsAction.ClearSignature) },
                )
            }
            item {
                ActionCard(
                    title = stringResource(Res.string.demo_reset),
                    hint = stringResource(Res.string.demo_reset_hint),
                    style = ButtonStyle.Danger,
                    onClick = { confirmReset = true },
                )
            }

            item { SectionHeader(stringResource(Res.string.demo_section_design)) }
            item {
                ActionCard(
                    title = stringResource(Res.string.demo_catalog),
                    hint = stringResource(Res.string.demo_catalog_hint),
                    onClick = onOpenCatalog,
                )
            }
        }
    }

    if (confirmReset) {
        ConfirmDialog(
            title = stringResource(Res.string.demo_reset_confirm_title),
            message = stringResource(Res.string.demo_reset_confirm_message),
            confirmLabel = stringResource(Res.string.demo_reset_confirm_action),
            onConfirm = {
                confirmReset = false
                onAction(DemoControlsAction.ResetData)
            },
            onDismiss = { confirmReset = false },
            destructive = true,
        )
    }
}

/** The catalog is only a viewer, so it sits under the same top bar as the other demo screen. */
@Composable
internal fun CatalogScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(title = stringResource(Res.string.demo_catalog), onBack = onBack) },
    ) { padding ->
        ComponentCatalog(Modifier.padding(padding))
    }
}

@Composable
private fun ActionCard(
    title: String,
    hint: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Secondary,
    extra: @Composable () -> Unit = {},
) {
    EdmsCard(modifier) {
        EdmsButton(text = title, onClick = onClick, style = style, modifier = Modifier.fillMaxWidth())
        Text(
            text = hint,
            style = EdmsTheme.typography.bodySmall,
            color = EdmsTheme.colors.textMuted,
            modifier = Modifier.padding(top = EdmsTheme.spacing.sm),
        )
        extra()
    }
}

private fun Scenario.title(): StringResource = when (this) {
    Scenario.Normal -> Res.string.demo_scenario_normal
    Scenario.Slow -> Res.string.demo_scenario_slow
    Scenario.Empty -> Res.string.demo_scenario_empty
    Scenario.Error -> Res.string.demo_scenario_error
    Scenario.NoPermission -> Res.string.demo_scenario_no_permission
}

private fun Scenario.hint(): StringResource = when (this) {
    Scenario.Normal -> Res.string.demo_scenario_normal_hint
    Scenario.Slow -> Res.string.demo_scenario_slow_hint
    Scenario.Empty -> Res.string.demo_scenario_empty_hint
    Scenario.Error -> Res.string.demo_scenario_error_hint
    Scenario.NoPermission -> Res.string.demo_scenario_no_permission_hint
}

@Preview
@Composable
private fun DemoControlsPreview() {
    EdmsTheme(darkTheme = false) {
        DemoControlsScreen(DemoControlsUiState(Scenario.Slow, "47"), remember { SnackbarHostState() }, {}, {}, {})
    }
}

@Preview
@Composable
private fun DemoControlsDarkPreview() {
    EdmsTheme(darkTheme = true) {
        DemoControlsScreen(DemoControlsUiState(), remember { SnackbarHostState() }, {}, {}, {})
    }
}
