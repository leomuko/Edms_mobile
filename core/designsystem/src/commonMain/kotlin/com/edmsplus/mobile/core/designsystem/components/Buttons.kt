package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.resources.Res
import com.edmsplus.mobile.core.designsystem.resources.ds_loading
import org.jetbrains.compose.resources.stringResource

enum class ButtonStyle { Primary, Secondary, Danger, Text }

/**
 * The one button. At most one [ButtonStyle.Primary] per screen. [loading] keeps the label, shows a spinner
 * and ignores taps, so double submits are impossible from the UI (the ViewModel guards too).
 */
@Composable
fun EdmsButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
) {
    val colors = EdmsTheme.colors
    val interactive = enabled && !loading
    val dimmed = !enabled && !loading
    val container: Color
    val content: Color
    var border: BorderStroke? = null
    when (style) {
        ButtonStyle.Primary -> {
            container = if (dimmed) colors.border else colors.primary
            content = if (dimmed) colors.textMuted else colors.onPrimary
        }
        ButtonStyle.Secondary -> {
            container = colors.surface
            content = if (dimmed) colors.textMuted else colors.text
            border = BorderStroke(1.dp, colors.border)
        }
        ButtonStyle.Danger -> {
            container = if (dimmed) colors.border else colors.dangerSolid
            content = if (dimmed) colors.textMuted else colors.onDangerSolid
        }
        ButtonStyle.Text -> {
            container = Color.Transparent
            content = if (dimmed) colors.textMuted else colors.primary
        }
    }
    val loadingText = stringResource(Res.string.ds_loading)
    Surface(
        onClick = onClick,
        enabled = interactive,
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics { if (loading) stateDescription = loadingText },
        shape = EdmsTheme.shapes.medium,
        color = container,
        contentColor = content,
        border = border,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (style == ButtonStyle.Text) 12.dp else 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = content, strokeWidth = 2.dp)
            } else if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Text(text, style = EdmsTheme.typography.button, textAlign = TextAlign.Center)
        }
    }
}

/** 48 dp touch target icon button. [contentDescription] is required: icon-only controls must be named. */
@Composable
fun EdmsIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = EdmsTheme.colors.text,
    filled: Boolean = false,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (filled) EdmsTheme.colors.raised else Color.Transparent,
            contentColor = tint,
            disabledContentColor = EdmsTheme.colors.textMuted.copy(alpha = 0.5f),
        ),
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(22.dp))
    }
}
