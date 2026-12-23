package com.edmsplus.mobile.feature.documents.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.components.PersonRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.documents.ShareInfo
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_share
import com.edmsplus.mobile.feature.documents.resources.docs_share_copy
import com.edmsplus.mobile.feature.documents.resources.docs_share_copy_link
import com.edmsplus.mobile.feature.documents.resources.docs_share_people
import com.edmsplus.mobile.feature.documents.support.label
import org.jetbrains.compose.resources.stringResource

/** B11: share a copy through the system sheet, copy the link when allowed, and see who has access (read only). */
@Composable
internal fun ShareSheet(info: LoadState<ShareInfo>, busy: Boolean, onAction: (DetailAction) -> Unit, onDismiss: () -> Unit) {
    EdmsBottomSheet(onDismiss = onDismiss, title = stringResource(Res.string.docs_share)) {
        StateHost(info, onRetry = { onAction(DetailAction.OpenShare) }, skeleton = { ListSkeleton(rows = 3) }) { share ->
            Column {
                ListRow(
                    title = stringResource(Res.string.docs_share_copy),
                    leading = { IconTile(EdmsIcons.Share2) },
                    onClick = if (busy) null else ({ onAction(DetailAction.ShareCopy) }),
                    titleStrong = true,
                )
                val linkAllowed = share.link != null
                ListRow(
                    title = stringResource(Res.string.docs_share_copy_link),
                    subtitle = if (linkAllowed) null else share.linkUnavailableReason,
                    leading = { IconTile(EdmsIcons.Link, tone = if (linkAllowed) Tone.Info else Tone.Neutral) },
                    onClick = if (linkAllowed) ({ onAction(DetailAction.CopyLink) }) else null,
                    titleStrong = true,
                )
                SectionHeader(stringResource(Res.string.docs_share_people), Modifier.padding(horizontal = EdmsTheme.spacing.lg))
                share.people.forEach { entry ->
                    PersonRow(
                        person = entry.person.toUi(),
                        trailing = { Text(entry.access.label(), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted) },
                    )
                }
            }
        }
    }
}
