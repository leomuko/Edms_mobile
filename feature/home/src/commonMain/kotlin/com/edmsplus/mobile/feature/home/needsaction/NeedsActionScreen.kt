package com.edmsplus.mobile.feature.home.needsaction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ChipItem
import com.edmsplus.mobile.core.designsystem.components.DataErrorState
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.FilterChipRow
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.home.ActionBucket
import com.edmsplus.mobile.core.domain.home.NeedsActionItem
import com.edmsplus.mobile.core.domain.home.NeedsActionKind
import com.edmsplus.mobile.core.domain.home.NeedsActionList
import com.edmsplus.mobile.feature.home.common.NeedsActionRow
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_all_caught_up
import com.edmsplus.mobile.feature.home.resources.home_all_caught_up_message
import com.edmsplus.mobile.feature.home.resources.home_bucket_later
import com.edmsplus.mobile.feature.home.resources.home_bucket_overdue
import com.edmsplus.mobile.feature.home.resources.home_bucket_today
import com.edmsplus.mobile.feature.home.resources.home_filter_all
import com.edmsplus.mobile.feature.home.resources.home_filter_empty
import com.edmsplus.mobile.feature.home.resources.home_filter_empty_message
import com.edmsplus.mobile.feature.home.resources.home_kind_circular
import com.edmsplus.mobile.feature.home.resources.home_kind_letter
import com.edmsplus.mobile.feature.home.resources.home_kind_memo
import com.edmsplus.mobile.feature.home.resources.home_kind_workflow
import com.edmsplus.mobile.feature.home.resources.home_needs_action_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

private const val ALL_ID = "all"

@Composable
internal fun NeedsActionScreen(state: NeedsActionUiState, onAction: (NeedsActionAction) -> Unit) {
    EdmsScaffold(
        topBar = { EdmsTopBar(stringResource(Res.string.home_needs_action_title), onBack = { onAction(NeedsActionAction.Back) }) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val counts = (state.list as? LoadState.Content)?.value
            if (counts != null) {
                Filters(state.kind, counts, onSelect = { onAction(NeedsActionAction.SelectKind(it)) })
            }
            when (val list = state.list) {
                LoadState.Loading -> ListSkeleton()
                is LoadState.Failed -> DataErrorState(list.error, onRetry = { onAction(NeedsActionAction.Retry) })
                is LoadState.Content -> if (list.value.items.isEmpty() && list.value.total > 0) {
                    EmptyState(
                        title = stringResource(Res.string.home_filter_empty),
                        message = stringResource(Res.string.home_filter_empty_message),
                        icon = EdmsIcons.ListFilter,
                    )
                } else if (list.value.items.isEmpty()) {
                    EmptyState(
                        title = stringResource(Res.string.home_all_caught_up),
                        message = stringResource(Res.string.home_all_caught_up_message),
                        icon = EdmsIcons.CircleCheck,
                    )
                } else {
                    Groups(state, onOpen = { onAction(NeedsActionAction.Open(it)) })
                }
            }
        }
    }
}

@Composable
private fun Filters(selected: NeedsActionKind?, list: NeedsActionList, onSelect: (NeedsActionKind?) -> Unit) {
    val kinds = NeedsActionKind.entries.filter { (list.countsByKind[it] ?: 0) > 0 }
    val items = buildList {
        add(ChipItem(ALL_ID, stringResource(Res.string.home_filter_all), list.total))
        kinds.forEach { add(ChipItem(it.name, stringResource(it.labelRes()), list.countsByKind[it])) }
    }
    FilterChipRow(
        items = items,
        selectedId = selected?.name ?: ALL_ID,
        onSelect = { id -> onSelect(if (id == ALL_ID) null else NeedsActionKind.valueOf(id)) },
        modifier = Modifier.padding(vertical = EdmsTheme.spacing.sm),
    )
}

@Composable
private fun Groups(state: NeedsActionUiState, onOpen: (NeedsActionItem) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs),
    ) {
        state.groups.forEach { group ->
            item(key = "header-${group.bucket}") { SectionHeader(stringResource(group.bucket.labelRes())) }
            item(key = "card-${group.bucket}") {
                EdmsCard(contentPadding = PaddingValues(0.dp)) {
                    group.items.forEachIndexed { index, item ->
                        if (index > 0) EdmsDivider()
                        NeedsActionRow(item, state.now, state.zone, onClick = { onOpen(item) })
                    }
                }
            }
        }
    }
}

private fun NeedsActionKind.labelRes(): StringResource = when (this) {
    NeedsActionKind.WORKFLOW -> Res.string.home_kind_workflow
    NeedsActionKind.MEMO -> Res.string.home_kind_memo
    NeedsActionKind.LETTER -> Res.string.home_kind_letter
    NeedsActionKind.CIRCULAR -> Res.string.home_kind_circular
}

private fun ActionBucket.labelRes(): StringResource = when (this) {
    ActionBucket.OVERDUE -> Res.string.home_bucket_overdue
    ActionBucket.TODAY -> Res.string.home_bucket_today
    ActionBucket.LATER -> Res.string.home_bucket_later
}

@Preview
@Composable
private fun NeedsActionLoadingPreview() = EdmsTheme {
    NeedsActionScreen(NeedsActionUiState(), {})
}
