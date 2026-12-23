package com.edmsplus.mobile.feature.auth.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost

/** Frame for the form screens of the signed-out flow: a scrolling column that keeps fields above the keyboard. */
@Composable
internal fun AuthLayout(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    snackbarHostState: SnackbarHostState? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = topBar,
        snackbarHost = { if (snackbarHostState != null) EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
            content = content,
        )
    }
}
