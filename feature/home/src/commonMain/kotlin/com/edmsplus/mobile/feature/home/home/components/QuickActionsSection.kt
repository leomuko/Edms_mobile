package com.edmsplus.mobile.feature.home.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.home.home.QuickAction
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_quick_actions
import com.edmsplus.mobile.feature.home.resources.home_quick_new_memo
import com.edmsplus.mobile.feature.home.resources.home_quick_new_task
import com.edmsplus.mobile.feature.home.resources.home_quick_scan
import com.edmsplus.mobile.feature.home.resources.home_quick_upload
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun QuickActionsSection(onClick: (QuickAction) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        SectionHeader(stringResource(Res.string.home_quick_actions))
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                Tile(EdmsIcons.Upload, stringResource(Res.string.home_quick_upload), Tone.Info, { onClick(QuickAction.Upload) }, Modifier.weight(1f))
                Tile(EdmsIcons.ScanLine, stringResource(Res.string.home_quick_scan), Tone.Info, { onClick(QuickAction.Scan) }, Modifier.weight(1f))
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
                Tile(EdmsIcons.Mail, stringResource(Res.string.home_quick_new_memo), Tone.Info, { onClick(QuickAction.NewMemo) }, Modifier.weight(1f))
                Tile(EdmsIcons.SquareCheck, stringResource(Res.string.home_quick_new_task), Tone.Info, { onClick(QuickAction.NewTask) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Tile(icon: ImageVector, label: String, tone: Tone, onClick: () -> Unit, modifier: Modifier) {
    EdmsCard(modifier.fillMaxHeight(), onClick = onClick, contentPadding = PaddingValues(EdmsTheme.spacing.md)) {
        Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md), verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tone = tone, size = 36.dp)
            Text(label, style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text, modifier = Modifier.weight(1f))
        }
    }
}
