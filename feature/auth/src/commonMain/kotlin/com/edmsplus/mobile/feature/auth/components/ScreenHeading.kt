package com.edmsplus.mobile.feature.auth.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.edmsplus.mobile.core.designsystem.EdmsTheme

/** Title and one supporting line at the top of a form screen. */
@Composable
internal fun ScreenHeading(title: String, message: String?, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
        Text(
            title,
            style = EdmsTheme.typography.title,
            color = EdmsTheme.colors.text,
            modifier = Modifier.semantics { heading() },
        )
        if (message != null) {
            Text(message, style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted)
        }
    }
}
