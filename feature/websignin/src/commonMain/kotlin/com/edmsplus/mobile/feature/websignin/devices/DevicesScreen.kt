package com.edmsplus.mobile.feature.websignin.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.websignin.WebSignInDevice
import com.edmsplus.mobile.feature.websignin.previewDevices
import com.edmsplus.mobile.feature.websignin.resources.Res
import com.edmsplus.mobile.feature.websignin.resources.websignin_devices_empty
import com.edmsplus.mobile.feature.websignin.resources.websignin_devices_empty_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_devices_last_used
import com.edmsplus.mobile.feature.websignin.resources.websignin_devices_remove
import com.edmsplus.mobile.feature.websignin.resources.websignin_devices_remove_confirm
import com.edmsplus.mobile.feature.websignin.resources.websignin_devices_remove_description
import com.edmsplus.mobile.feature.websignin.resources.websignin_devices_remove_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_devices_remove_phone_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_devices_remove_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_devices_this_phone
import com.edmsplus.mobile.feature.websignin.resources.websignin_devices_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun DevicesScreen(
    state: DevicesUiState,
    onAction: (DevicesAction) -> Unit,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
) {
    val formatter = remember { RelativeDateFormatter() }
    EdmsScaffold(
        topBar = { EdmsTopBar(stringResource(Res.string.websignin_devices_title), onBack = onBack) },
        snackbarHost = { EdmsSnackbarHost(snackbar) },
    ) { padding ->
        StateHost(
            state = state.devices,
            onRetry = { onAction(DevicesAction.Retry) },
            modifier = Modifier.padding(padding),
            emptyWhen = { it.isEmpty() },
            empty = {
                EmptyState(
                    stringResource(Res.string.websignin_devices_empty),
                    message = stringResource(Res.string.websignin_devices_empty_message),
                    icon = EdmsIcons.Smartphone,
                )
            },
        ) { devices ->
            LazyColumn(contentPadding = PaddingValues(vertical = EdmsTheme.spacing.sm)) {
                items(devices, key = { it.id.value }) { device ->
                    DeviceRow(device, formatter.format(device.lastUsedAt), state.removing) { onAction(DevicesAction.RemoveClicked(device)) }
                }
            }
        }
    }
    state.confirmingRemove?.let { device ->
        ConfirmDialog(
            title = stringResource(Res.string.websignin_devices_remove_title, device.name),
            message = stringResource(if (device.isThisPhone) Res.string.websignin_devices_remove_phone_message else Res.string.websignin_devices_remove_message),
            confirmLabel = stringResource(Res.string.websignin_devices_remove_confirm),
            onConfirm = { onAction(DevicesAction.RemoveConfirmed) },
            onDismiss = { onAction(DevicesAction.RemoveDismissed) },
            destructive = true,
        )
    }
}

@Composable
private fun DeviceRow(device: WebSignInDevice, lastUsed: String, removing: Boolean, onRemove: () -> Unit) {
    ListRow(
        title = device.name,
        subtitle = "${device.platform} · " + stringResource(Res.string.websignin_devices_last_used, lastUsed),
        leading = { IconTile(if (device.isThisPhone) EdmsIcons.Smartphone else EdmsIcons.Laptop, tone = if (device.isThisPhone) Tone.Success else Tone.Neutral) },
        trailing = {
            val description = stringResource(Res.string.websignin_devices_remove_description, device.name)
            Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                if (device.isThisPhone) StatusPill(stringResource(Res.string.websignin_devices_this_phone), tone = Tone.Success)
                EdmsButton(
                    stringResource(Res.string.websignin_devices_remove),
                    onRemove,
                    Modifier.semantics { contentDescription = description },
                    style = ButtonStyle.Text,
                    enabled = !removing,
                )
            }
        },
    )
}

@Preview
@Composable
private fun DevicesLightPreview() = EdmsTheme(darkTheme = false) {
    DevicesScreen(DevicesUiState(LoadState.Content(previewDevices)), {}, {}, remember { SnackbarHostState() })
}

@Preview
@Composable
private fun DevicesDarkPreview() = EdmsTheme(darkTheme = true) {
    DevicesScreen(DevicesUiState(LoadState.Content(previewDevices)), {}, {}, remember { SnackbarHostState() })
}
