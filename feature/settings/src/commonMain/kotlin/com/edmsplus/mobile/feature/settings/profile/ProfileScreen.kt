package com.edmsplus.mobile.feature.settings.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsRadioRow
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.aboveKeyboard
import com.edmsplus.mobile.core.domain.profile.Profile
import com.edmsplus.mobile.core.platform.ImageDecodeResult
import com.edmsplus.mobile.core.platform.ImageDecoder
import com.edmsplus.mobile.feature.settings.previewImageModule
import com.edmsplus.mobile.feature.settings.previewProfile
import com.edmsplus.mobile.feature.settings.resources.Res
import com.edmsplus.mobile.feature.settings.resources.profile_change_photo
import com.edmsplus.mobile.feature.settings.resources.profile_department
import com.edmsplus.mobile.feature.settings.resources.profile_discard
import com.edmsplus.mobile.feature.settings.resources.profile_discard_message
import com.edmsplus.mobile.feature.settings.resources.profile_discard_title
import com.edmsplus.mobile.feature.settings.resources.profile_edit
import com.edmsplus.mobile.feature.settings.resources.profile_email
import com.edmsplus.mobile.feature.settings.resources.profile_email_why
import com.edmsplus.mobile.feature.settings.resources.profile_job_title
import com.edmsplus.mobile.feature.settings.resources.profile_keep_editing
import com.edmsplus.mobile.feature.settings.resources.profile_language
import com.edmsplus.mobile.feature.settings.resources.profile_name
import com.edmsplus.mobile.feature.settings.resources.profile_name_required
import com.edmsplus.mobile.feature.settings.resources.profile_not_set
import com.edmsplus.mobile.feature.settings.resources.profile_other_name
import com.edmsplus.mobile.feature.settings.resources.profile_phone
import com.edmsplus.mobile.feature.settings.resources.profile_phone_invalid
import com.edmsplus.mobile.feature.settings.resources.profile_read_only_admin
import com.edmsplus.mobile.feature.settings.resources.profile_save
import com.edmsplus.mobile.feature.settings.resources.profile_signature
import com.edmsplus.mobile.feature.settings.resources.profile_signature_link
import com.edmsplus.mobile.feature.settings.resources.profile_time_zone
import com.edmsplus.mobile.feature.settings.resources.profile_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.koin.compose.KoinApplicationPreview
import org.koin.compose.koinInject

@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onAction: (ProfileAction) -> Unit,
    onChangePhoto: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = {
            EdmsTopBar(
                title = stringResource(Res.string.profile_title),
                onBack = { onAction(ProfileAction.Back) },
                actions = {
                    if (!state.editing && state.profile is com.edmsplus.mobile.core.common.LoadState.Content) {
                        EdmsIconButton(EdmsIcons.Pencil, stringResource(Res.string.profile_edit), { onAction(ProfileAction.StartEdit) })
                    }
                },
            )
        },
        bottomBar = {
            if (state.editing) {
                BottomActionBar {
                    EdmsButton(
                        text = stringResource(Res.string.profile_save),
                        onClick = { onAction(ProfileAction.Save) },
                        modifier = Modifier.weight(1f),
                        loading = state.saving,
                        enabled = !state.saving,
                    )
                }
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        StateHost(
            state = state.profile,
            onRetry = { onAction(ProfileAction.Retry) },
            modifier = Modifier.aboveKeyboard(padding).fillMaxSize(),
            skeleton = { DetailSkeleton() },
        ) { profile -> ProfileContent(profile, state, onAction, onChangePhoto) }
    }
    if (state.confirmingDiscard) {
        ConfirmDialog(
            title = stringResource(Res.string.profile_discard_title),
            message = stringResource(Res.string.profile_discard_message),
            confirmLabel = stringResource(Res.string.profile_discard),
            dismissLabel = stringResource(Res.string.profile_keep_editing),
            onConfirm = { onAction(ProfileAction.ConfirmDiscard) },
            onDismiss = { onAction(ProfileAction.KeepEditing) },
            destructive = true,
        )
    }
}

@Composable
private fun ProfileContent(profile: Profile, state: ProfileUiState, onAction: (ProfileAction) -> Unit, onChangePhoto: () -> Unit) {
    var picking by remember { mutableStateOf<Picker?>(null) }
    val form = state.form
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(EdmsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            ProfilePhoto(profile)
            EdmsButton(
                text = stringResource(Res.string.profile_change_photo),
                onClick = onChangePhoto,
                style = ButtonStyle.Text,
                loading = state.changingPhoto,
                enabled = !state.changingPhoto,
                leadingIcon = EdmsIcons.Camera,
            )
        }
        if (state.editing && form != null) {
            EdmsTextField(
                value = form.name,
                onValueChange = { onAction(ProfileAction.NameChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(Res.string.profile_name),
                error = state.errors.name?.let { stringResource(Res.string.profile_name_required) },
            )
            EdmsTextField(
                value = form.otherName,
                onValueChange = { onAction(ProfileAction.OtherNameChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(Res.string.profile_other_name),
            )
            ReadOnly(stringResource(Res.string.profile_email), profile.email, stringResource(Res.string.profile_email_why))
            EdmsTextField(
                value = form.phone,
                onValueChange = { onAction(ProfileAction.PhoneChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(Res.string.profile_phone),
                error = state.errors.phone?.let { stringResource(Res.string.profile_phone_invalid) },
            )
            ReadOnly(stringResource(Res.string.profile_department), profile.department, stringResource(Res.string.profile_read_only_admin))
            ReadOnly(stringResource(Res.string.profile_job_title), profile.jobTitle, stringResource(Res.string.profile_read_only_admin))
            Choice(stringResource(Res.string.profile_language), languageName(form.language)) { picking = Picker.Language }
            Choice(stringResource(Res.string.profile_time_zone), form.timeZone) { picking = Picker.TimeZone }
        } else {
            ReadOnly(stringResource(Res.string.profile_name), profile.name)
            ReadOnly(stringResource(Res.string.profile_other_name), profile.otherName ?: stringResource(Res.string.profile_not_set))
            ReadOnly(stringResource(Res.string.profile_email), profile.email, stringResource(Res.string.profile_email_why))
            ReadOnly(stringResource(Res.string.profile_phone), profile.phone ?: stringResource(Res.string.profile_not_set))
            ReadOnly(stringResource(Res.string.profile_department), profile.department)
            ReadOnly(stringResource(Res.string.profile_job_title), profile.jobTitle)
            ReadOnly(stringResource(Res.string.profile_language), languageName(profile.language))
            ReadOnly(stringResource(Res.string.profile_time_zone), profile.timeZone)
        }
        SectionHeader(stringResource(Res.string.profile_signature))
        EdmsCard(onClick = { onAction(ProfileAction.OpenSignature) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.profile_signature_link),
                    modifier = Modifier.weight(1f),
                    style = EdmsTheme.typography.body,
                    color = EdmsTheme.colors.text,
                )
                Icon(EdmsIcons.ChevronRight, contentDescription = null, tint = EdmsTheme.colors.textMuted)
            }
        }
    }
    when (picking) {
        Picker.Language -> EdmsBottomSheet(onDismiss = { picking = null }, title = stringResource(Res.string.profile_language)) {
            Column(Modifier.selectableGroup()) {
                ProfileRules.languageOptions(form?.language.orEmpty()).forEach { (code, name) ->
                    EdmsRadioRow(name, form?.language == code, onClick = {
                        onAction(ProfileAction.LanguageChanged(code))
                        picking = null
                    })
                }
            }
        }
        Picker.TimeZone -> EdmsBottomSheet(onDismiss = { picking = null }, title = stringResource(Res.string.profile_time_zone)) {
            Column(Modifier.selectableGroup()) {
                ProfileRules.timeZoneOptions(form?.timeZone.orEmpty()).forEach { zone ->
                    EdmsRadioRow(zone, form?.timeZone == zone, onClick = {
                        onAction(ProfileAction.TimeZoneChanged(zone))
                        picking = null
                    })
                }
            }
        }
        null -> Unit
    }
}

private enum class Picker { Language, TimeZone }

private fun languageName(code: String): String = ProfileRules.Languages.firstOrNull { it.first == code }?.second ?: code

@Composable
private fun ProfilePhoto(profile: Profile) {
    val decoder = koinInject<ImageDecoder>()
    val photo = profile.photo
    val bitmap by produceState<ImageBitmap?>(null, photo) {
        value = (photo?.let { decoder.decode(it.bytes, maxDimensionPx = 512) } as? ImageDecodeResult.Decoded)?.image
    }
    val shown = bitmap
    if (shown != null) {
        Image(
            bitmap = shown,
            contentDescription = profile.name,
            modifier = Modifier.size(96.dp).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        Avatar(profile.name, size = 96.dp, colorKey = profile.avatarSeed.toString())
    }
}

@Composable
private fun ReadOnly(label: String, value: String, note: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
        Text(value, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)
        if (note != null) Text(note, style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
    }
}

@Composable
private fun Choice(label: String, value: String, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
        Text(label, style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
        EdmsCard(onClick = onClick) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(value, Modifier.weight(1f), style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)
                Icon(EdmsIcons.ChevronDown, contentDescription = null, tint = EdmsTheme.colors.textMuted)
            }
        }
    }
}

@Preview
@Composable
private fun ProfileLightPreview() = EdmsTheme(darkTheme = false) {
    KoinApplicationPreview({ modules(previewImageModule) }) {
        ProfileScreen(ProfileUiState(LoadState.Content(previewProfile)), {}, {}, remember { SnackbarHostState() })
    }
}

@Preview
@Composable
private fun ProfileDarkPreview() = EdmsTheme(darkTheme = true) {
    KoinApplicationPreview({ modules(previewImageModule) }) {
        ProfileScreen(ProfileUiState(LoadState.Content(previewProfile)), {}, {}, remember { SnackbarHostState() })
    }
}
