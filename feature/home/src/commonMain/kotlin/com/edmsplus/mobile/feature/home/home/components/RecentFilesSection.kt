package com.edmsplus.mobile.feature.home.home.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.FileRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.ui.formatFileSize
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_file_meta
import com.edmsplus.mobile.feature.home.resources.home_no_recent_files
import com.edmsplus.mobile.feature.home.resources.home_recent_files
import com.edmsplus.mobile.feature.home.resources.home_see_all
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RecentFilesSection(
    state: LoadState<List<FileItem>>,
    onRetry: () -> Unit,
    onOpen: (FileItem) -> Unit,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SectionHeader(
            title = stringResource(Res.string.home_recent_files),
            actionLabel = stringResource(Res.string.home_see_all),
            onAction = onSeeAll,
        )
        SectionContent(state, onRetry, skeletonRows = 3) { files ->
            if (files.isEmpty()) {
                EdmsCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.home_no_recent_files), style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted)
                }
            } else {
                val dates = remember { RelativeDateFormatter() }
                EdmsCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    files.forEachIndexed { index, file ->
                        if (index > 0) EdmsDivider()
                        FileRow(
                            name = file.name,
                            kind = file.kind.toUi(),
                            meta = stringResource(Res.string.home_file_meta, formatFileSize(file.sizeBytes), dates.format(file.modifiedAt)),
                            onClick = { onOpen(file) },
                        )
                    }
                }
            }
        }
    }
}
