package com.edmsplus.mobile.feature.workflows.sign

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsChip
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsSwitchRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_include_date
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_include_name
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_larger
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_next_page
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_page_of
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_position
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_preset_bottom_center
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_preset_bottom_left
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_preset_bottom_right
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_preset_center
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_preset_top_left
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_preset_top_right
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_previous_page
import com.edmsplus.mobile.feature.workflows.resources.wf_sign_smaller
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun PageSwitcher(page: Int, pageCount: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (pageCount <= 1) return
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        EdmsIconButton(EdmsIcons.ChevronLeft, stringResource(Res.string.wf_sign_previous_page), { onSelect(page - 1) }, enabled = page > 1)
        Text(
            stringResource(Res.string.wf_sign_page_of, page, pageCount),
            style = EdmsTheme.typography.bodyStrong,
            color = EdmsTheme.colors.text,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        EdmsIconButton(EdmsIcons.ChevronRight, stringResource(Res.string.wf_sign_next_page), { onSelect(page + 1) }, enabled = page < pageCount)
    }
}

/** The way to place and size the signature without dragging: fixed spots plus smaller and larger. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlacementControls(canShrink: Boolean, canGrow: Boolean, onAction: (SignAction) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
        SectionHeader(stringResource(Res.string.wf_sign_position))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PlacementPreset.entries.forEach { preset ->
                EdmsChip(stringResource(preset.label()), selected = false, onClick = { onAction(SignAction.PresetSelected(preset)) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            EdmsButton(
                stringResource(Res.string.wf_sign_smaller),
                onClick = { onAction(SignAction.Resized(-PlacementMath.SIZE_STEP)) },
                modifier = Modifier.weight(1f),
                style = ButtonStyle.Secondary,
                enabled = canShrink,
                leadingIcon = EdmsIcons.Minus,
            )
            EdmsButton(
                stringResource(Res.string.wf_sign_larger),
                onClick = { onAction(SignAction.Resized(PlacementMath.SIZE_STEP)) },
                modifier = Modifier.weight(1f),
                style = ButtonStyle.Secondary,
                enabled = canGrow,
                leadingIcon = EdmsIcons.Plus,
            )
        }
    }
}

@Composable
fun SignOptionsRows(state: SignUiState, onAction: (SignAction) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        EdmsSwitchRow(
            title = stringResource(Res.string.wf_sign_include_name),
            checked = state.options.includeName,
            onCheckedChange = { onAction(SignAction.IncludeNameChanged(it)) },
        )
        EdmsSwitchRow(
            title = stringResource(Res.string.wf_sign_include_date),
            checked = state.options.includeDate,
            onCheckedChange = { onAction(SignAction.IncludeDateChanged(it)) },
        )
    }
}

private fun PlacementPreset.label(): StringResource = when (this) {
    PlacementPreset.TopLeft -> Res.string.wf_sign_preset_top_left
    PlacementPreset.TopRight -> Res.string.wf_sign_preset_top_right
    PlacementPreset.Center -> Res.string.wf_sign_preset_center
    PlacementPreset.BottomLeft -> Res.string.wf_sign_preset_bottom_left
    PlacementPreset.BottomCenter -> Res.string.wf_sign_preset_bottom_center
    PlacementPreset.BottomRight -> Res.string.wf_sign_preset_bottom_right
}

