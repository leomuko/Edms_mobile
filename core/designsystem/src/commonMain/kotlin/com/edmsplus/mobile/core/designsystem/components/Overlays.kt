package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.resources.Res
import com.edmsplus.mobile.core.designsystem.resources.ds_cancel
import com.edmsplus.mobile.core.designsystem.resources.ds_close
import com.edmsplus.mobile.core.designsystem.resources.ds_more_options
import com.edmsplus.mobile.core.designsystem.resources.ds_sheet_grabber
import org.jetbrains.compose.resources.stringResource

/**
 * Modal bottom sheet with grabber, tinted [icon] tile, title, optional subtitle and a close button.
 * [content] scrolls when [scrollable] is true; pass false when it holds its own lazy list (for example `PersonPicker`).
 * The sheet insets itself for the navigation bar and keyboard.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EdmsBottomSheet(
    onDismiss: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = EdmsTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = EdmsTheme.shapes.sheet,
        containerColor = colors.surface,
        contentColor = colors.text,
        scrimColor = colors.scrim,
        dragHandle = {
            val description = stringResource(Res.string.ds_sheet_grabber)
            Box(
                Modifier
                    .padding(vertical = 10.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(EdmsTheme.shapes.pill)
                    .background(colors.border)
                    .semantics { contentDescription = description },
            )
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (icon != null) IconTile(icon, tone = Tone.Info, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = EdmsTheme.typography.heading, modifier = Modifier.semantics { heading() })
                if (subtitle != null) Text(subtitle, style = EdmsTheme.typography.bodySmall, color = colors.textMuted)
            }
            EdmsIconButton(EdmsIcons.X, stringResource(Res.string.ds_close), onDismiss, filled = true)
        }
        EdmsDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .let { if (scrollable) it.verticalScroll(rememberScrollState()) else it }
                .padding(horizontal = 16.dp, vertical = 16.dp),
            content = content,
        )
    }
}

/** Confirmation naming the thing affected. Set [destructive] for deletes and rejections. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String = stringResource(Res.string.ds_cancel),
    destructive: Boolean = false,
) {
    val colors = EdmsTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        shape = EdmsTheme.shapes.tile,
        containerColor = colors.surface,
        titleContentColor = colors.text,
        textContentColor = colors.textMuted,
        title = { Text(title, style = EdmsTheme.typography.heading) },
        text = { Text(message, style = EdmsTheme.typography.body) },
        confirmButton = {
            EdmsButton(
                confirmLabel,
                onClick = onConfirm,
                style = if (destructive) ButtonStyle.Danger else ButtonStyle.Primary,
            )
        },
        dismissButton = { EdmsButton(dismissLabel, onClick = onDismiss, style = ButtonStyle.Text) },
    )
}

@Immutable
data class MenuAction(
    val label: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    val destructive: Boolean = false,
)

/** The "more" (three dots) button with its dropdown. Leave out actions the user may not do instead of disabling them. */
@Composable
fun OverflowMenu(
    actions: List<MenuAction>,
    modifier: Modifier = Modifier,
    contentDescription: String = stringResource(Res.string.ds_more_options),
) {
    if (actions.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    val colors = EdmsTheme.colors
    Box(modifier) {
        EdmsIconButton(EdmsIcons.EllipsisVertical, contentDescription, onClick = { expanded = true })
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = EdmsTheme.shapes.medium,
            containerColor = colors.surface,
        ) {
            actions.forEach { action ->
                val tint = if (action.destructive) colors.danger.content else colors.text
                DropdownMenuItem(
                    text = { Text(action.label, style = EdmsTheme.typography.body, color = tint) },
                    leadingIcon = action.icon?.let { { Icon(it, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) } },
                    onClick = {
                        expanded = false
                        action.onClick()
                    },
                )
            }
        }
    }
}
