package com.edmsplus.mobile.feature.websignin.request

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.websignin.resources.Res
import com.edmsplus.mobile.feature.websignin.resources.websignin_ended_approved_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_ended_approved_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_ended_cancelled_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_ended_cancelled_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_ended_change_password
import com.edmsplus.mobile.feature.websignin.resources.websignin_ended_denied_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_ended_denied_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_ended_done
import com.edmsplus.mobile.feature.websignin.resources.websignin_ended_expired_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_ended_expired_title
import com.edmsplus.mobile.feature.websignin.resources.websignin_ended_reported_advice
import com.edmsplus.mobile.feature.websignin.resources.websignin_ended_reported_message
import com.edmsplus.mobile.feature.websignin.resources.websignin_ended_reported_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private class EndedCopy(val title: StringResource, val message: StringResource, val icon: ImageVector, val tone: Tone)

private fun RequestEnd.copy() = when (this) {
    RequestEnd.Approved -> EndedCopy(Res.string.websignin_ended_approved_title, Res.string.websignin_ended_approved_message, EdmsIcons.CircleCheck, Tone.Success)
    RequestEnd.Denied -> EndedCopy(Res.string.websignin_ended_denied_title, Res.string.websignin_ended_denied_message, EdmsIcons.Ban, Tone.Neutral)
    RequestEnd.Reported -> EndedCopy(Res.string.websignin_ended_reported_title, Res.string.websignin_ended_reported_message, EdmsIcons.ShieldAlert, Tone.Warning)
    RequestEnd.Cancelled -> EndedCopy(Res.string.websignin_ended_cancelled_title, Res.string.websignin_ended_cancelled_message, EdmsIcons.CircleX, Tone.Danger)
    RequestEnd.Expired -> EndedCopy(Res.string.websignin_ended_expired_title, Res.string.websignin_ended_expired_message, EdmsIcons.Hourglass, Tone.Warning)
}

/** The request is over. The form and the Approve button are gone, so nothing can be approved from here. */
@Composable
internal fun EndedContent(state: RequestUiState.Ended, onChangePassword: () -> Unit, onDone: () -> Unit) {
    val spacing = EdmsTheme.spacing
    val copy = state.end.copy()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconTile(copy.icon, tone = copy.tone, size = 72.dp)
        Text(
            stringResource(copy.title),
            style = EdmsTheme.typography.title,
            color = EdmsTheme.colors.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
        )
        Text(stringResource(copy.message), style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted, textAlign = TextAlign.Center)
        if (state.end == RequestEnd.Reported) {
            InfoBanner(text = stringResource(Res.string.websignin_ended_reported_advice), tone = Tone.Warning)
            EdmsButton(stringResource(Res.string.websignin_ended_change_password), onChangePassword, Modifier.fillMaxWidth(), leadingIcon = EdmsIcons.ExternalLink)
            EdmsButton(stringResource(Res.string.websignin_ended_done), onDone, Modifier.fillMaxWidth(), style = ButtonStyle.Text)
        } else {
            EdmsButton(stringResource(Res.string.websignin_ended_done), onDone, Modifier.fillMaxWidth())
        }
    }
}
