package com.edmsplus.mobile.feature.websignin.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextDecoration
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.websignin.BackupCode
import com.edmsplus.mobile.feature.websignin.resources.Res
import com.edmsplus.mobile.feature.websignin.resources.websignin_backup_code_used
import com.edmsplus.mobile.feature.websignin.resources.websignin_backup_copy
import com.edmsplus.mobile.feature.websignin.resources.websignin_backup_save
import org.jetbrains.compose.resources.stringResource

/** The codes in two columns with Copy and Save as file. Used codes are struck through and say so in words. */
@Composable
internal fun BackupCodesPanel(
    codes: List<BackupCode>,
    onCopy: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = EdmsTheme.spacing
    EdmsCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
            codes.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                    pair.forEach { code -> CodeCell(code, Modifier.weight(1f)) }
                    if (pair.size == 1) Row(Modifier.weight(1f)) {}
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                EdmsButton(
                    stringResource(Res.string.websignin_backup_copy),
                    onCopy,
                    Modifier.weight(1f),
                    style = ButtonStyle.Secondary,
                    leadingIcon = EdmsIcons.Copy,
                )
                EdmsButton(
                    stringResource(Res.string.websignin_backup_save),
                    onSave,
                    Modifier.weight(1f),
                    style = ButtonStyle.Secondary,
                    leadingIcon = EdmsIcons.Download,
                )
            }
        }
    }
}

@Composable
private fun CodeCell(code: BackupCode, modifier: Modifier) {
    val usedLabel = stringResource(Res.string.websignin_backup_code_used)
    val spoken = spokenCode(code.code) + if (code.used) ", $usedLabel" else ""
    Column(modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Text(
            code.code,
            style = EdmsTheme.typography.subheading,
            color = if (code.used) EdmsTheme.colors.textMuted else EdmsTheme.colors.text,
            textDecoration = if (code.used) TextDecoration.LineThrough else null,
        )
        if (code.used) Text(usedLabel, style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
    }
}

/** "R4KM-9TWD" read as "R 4 K M, 9 T W D", one character at a time. */
private fun spokenCode(code: String): String = code.split('-').joinToString(", ") { spokenDigits(it) }
