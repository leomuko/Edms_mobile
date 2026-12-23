package com.edmsplus.mobile.core.designsystem.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * Every design system component in scrollable sections. Used for visual checks and by the demo module.
 * Wrap it in `EdmsTheme(darkTheme = ...)` to see a theme.
 */
@Composable
fun ComponentCatalog(modifier: Modifier = Modifier) {
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(title = "Component catalog", onBack = null) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = EdmsTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
        ) {
            CatalogTokens()
            CatalogActions()
            CatalogInputs()
            CatalogNavigation()
            CatalogContent()
            CatalogPeopleAndFiles()
            CatalogWorkflow()
            CatalogStates()
            CatalogOverlays()
        }
    }
}

@Composable
internal fun CatalogSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
        EdmsDivider()
        SectionHeader(title)
        content()
    }
}

@Composable
internal fun Caption(text: String) {
    Text(text, style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
}

@Preview
@Composable
private fun ComponentCatalogLightPreview() {
    EdmsTheme(darkTheme = false) { ComponentCatalog() }
}

@Preview
@Composable
private fun ComponentCatalogDarkPreview() {
    EdmsTheme(darkTheme = true) { ComponentCatalog() }
}
