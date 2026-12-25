package com.edmsplus.mobile.feature.documents.browse

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_banner_dismiss
import com.edmsplus.mobile.feature.documents.resources.docs_banner_failed
import com.edmsplus.mobile.feature.documents.resources.docs_banner_uploading
import com.edmsplus.mobile.feature.documents.resources.docs_banner_view
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What the uploads are doing while the user is elsewhere. Failures can be dismissed once nothing is running. */
@Composable
internal fun UploadBanner(status: UploadStatus, onAction: (BrowseAction) -> Unit) {
    val uploading = status.uploading > 0
    Row(
        Modifier.padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InfoBanner(
            text = if (uploading) {
                pluralStringResource(Res.plurals.docs_banner_uploading, status.uploading, status.uploading)
            } else {
                pluralStringResource(Res.plurals.docs_banner_failed, status.failed, status.failed)
            },
            modifier = Modifier.weight(1f),
            tone = if (uploading) Tone.Info else Tone.Danger,
            actionLabel = stringResource(Res.string.docs_banner_view),
            onAction = { onAction(BrowseAction.ViewUploads) },
        )
        if (!uploading) EdmsIconButton(EdmsIcons.X, stringResource(Res.string.docs_banner_dismiss), { onAction(BrowseAction.DismissUploads) })
    }
}
