package com.edmsplus.mobile.feature.workspacetools

import androidx.compose.runtime.Composable
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.feature.workspacetools.resources.*
import org.jetbrains.compose.resources.stringResource

/** Asks before leaving a form with unsaved input. */
@Composable
internal fun DiscardDialog(message: String, onDiscard: () -> Unit, onKeep: () -> Unit) = ConfirmDialog(
    title = stringResource(Res.string.tools_discard_title),
    message = message,
    confirmLabel = stringResource(Res.string.tools_discard),
    dismissLabel = stringResource(Res.string.tools_keep_editing),
    onConfirm = onDiscard,
    onDismiss = onKeep,
    destructive = true,
)
