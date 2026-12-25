package com.edmsplus.mobile.feature.documents.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.ChipItem
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSearchField
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.FileIcon
import com.edmsplus.mobile.core.designsystem.components.FilterChipRow
import com.edmsplus.mobile.core.designsystem.components.FolderIcon
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.documents.SearchKind
import com.edmsplus.mobile.core.domain.documents.SearchResults
import com.edmsplus.mobile.core.domain.documents.SearchScope
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_back
import com.edmsplus.mobile.feature.documents.resources.docs_kind_any
import com.edmsplus.mobile.feature.documents.resources.docs_kind_excel
import com.edmsplus.mobile.feature.documents.resources.docs_kind_image
import com.edmsplus.mobile.feature.documents.resources.docs_kind_pdf
import com.edmsplus.mobile.feature.documents.resources.docs_kind_word
import com.edmsplus.mobile.feature.documents.resources.docs_recent_clear
import com.edmsplus.mobile.feature.documents.resources.docs_recent_empty
import com.edmsplus.mobile.feature.documents.resources.docs_recent_empty_hint
import com.edmsplus.mobile.feature.documents.resources.docs_recent_remove
import com.edmsplus.mobile.feature.documents.resources.docs_recent_searches
import com.edmsplus.mobile.feature.documents.resources.docs_scope_all
import com.edmsplus.mobile.feature.documents.resources.docs_scope_files
import com.edmsplus.mobile.feature.documents.resources.docs_scope_folders
import com.edmsplus.mobile.feature.documents.resources.docs_scope_text
import com.edmsplus.mobile.feature.documents.resources.docs_search_clear_filters
import com.edmsplus.mobile.feature.documents.resources.docs_search_field
import com.edmsplus.mobile.feature.documents.resources.docs_search_no_results
import com.edmsplus.mobile.feature.documents.resources.docs_search_no_results_filters
import com.edmsplus.mobile.feature.documents.resources.docs_search_no_results_hint
import com.edmsplus.mobile.feature.documents.resources.docs_search_text_page
import com.edmsplus.mobile.feature.documents.resources.docs_section_files
import com.edmsplus.mobile.feature.documents.resources.docs_section_folders
import com.edmsplus.mobile.feature.documents.resources.docs_section_text
import org.jetbrains.compose.resources.stringResource

/** B8. The field has focus on open; before typing it lists recent searches. */
@Composable
fun SearchScreen(state: SearchUiState, onBack: () -> Unit, onAction: (SearchAction) -> Unit) {
    EdmsScaffold(
        topBar = {
            Row(
                // Not an EdmsTopBar, so it keeps clear of the status bar and cutouts itself.
                modifier = Modifier.fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(end = EdmsTheme.spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EdmsIconButton(EdmsIcons.ArrowLeft, stringResource(Res.string.docs_back), onBack)
                EdmsSearchField(
                    value = state.query,
                    onValueChange = { onAction(SearchAction.QueryChanged(it)) },
                    modifier = Modifier.weight(1f),
                    placeholder = stringResource(Res.string.docs_search_field),
                    onSearch = { onAction(SearchAction.Submit) },
                    autoFocus = true,
                )
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()).consumeWindowInsets(padding).imePadding()) {
            Chips(state, onAction)
            if (!state.hasQuery) {
                RecentList(state, onAction)
            } else {
                val results = state.results ?: LoadState.Loading
                StateHost(
                    state = results,
                    onRetry = { onAction(SearchAction.Retry) },
                    modifier = Modifier.weight(1f),
                    skeleton = { ListSkeleton() },
                    emptyWhen = { it.isEmpty },
                    empty = { NoResults(state, onAction) },
                ) { found ->
                    ResultList(found, padding.calculateBottomPadding(), onAction)
                }
            }
        }
    }
}

@Composable
private fun Chips(state: SearchUiState, onAction: (SearchAction) -> Unit) {
    val scopes = listOf(
        ChipItem(SearchScope.ALL.name, stringResource(Res.string.docs_scope_all)),
        ChipItem(SearchScope.FILES.name, stringResource(Res.string.docs_scope_files)),
        ChipItem(SearchScope.FOLDERS.name, stringResource(Res.string.docs_scope_folders)),
        ChipItem(SearchScope.TEXT.name, stringResource(Res.string.docs_scope_text)),
    )
    val kinds = listOf(
        ChipItem(SearchKind.ANY.name, stringResource(Res.string.docs_kind_any)),
        ChipItem(SearchKind.PDF.name, stringResource(Res.string.docs_kind_pdf)),
        ChipItem(SearchKind.WORD.name, stringResource(Res.string.docs_kind_word)),
        ChipItem(SearchKind.EXCEL.name, stringResource(Res.string.docs_kind_excel)),
        ChipItem(SearchKind.IMAGE.name, stringResource(Res.string.docs_kind_image)),
    )
    FilterChipRow(scopes, state.scope.name, { onAction(SearchAction.ScopeChanged(SearchScope.valueOf(it))) })
    FilterChipRow(kinds, state.kind.name, { onAction(SearchAction.KindChanged(SearchKind.valueOf(it))) })
}

@Composable
private fun RecentList(state: SearchUiState, onAction: (SearchAction) -> Unit) {
    if (state.recent.isEmpty()) {
        EmptyState(stringResource(Res.string.docs_recent_empty), message = stringResource(Res.string.docs_recent_empty_hint), icon = EdmsIcons.Search)
        return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = EdmsTheme.spacing.lg)) {
        item(key = "header") {
            SectionHeader(
                stringResource(Res.string.docs_recent_searches),
                Modifier.padding(horizontal = EdmsTheme.spacing.lg),
                actionLabel = stringResource(Res.string.docs_recent_clear),
                onAction = { onAction(SearchAction.ClearRecent) },
            )
        }
        items(state.recent, key = { it }) { query ->
            ListRow(
                title = query,
                leading = { Icon(EdmsIcons.History, null, tint = EdmsTheme.colors.textMuted) },
                trailing = { EdmsIconButton(EdmsIcons.X, stringResource(Res.string.docs_recent_remove, query), { onAction(SearchAction.RemoveRecent(query)) }) },
                onClick = { onAction(SearchAction.UseRecent(query)) },
            )
        }
    }
}

@Composable
private fun NoResults(state: SearchUiState, onAction: (SearchAction) -> Unit) {
    EmptyState(
        title = stringResource(Res.string.docs_search_no_results, state.query.trim()),
        message = stringResource(if (state.filtered) Res.string.docs_search_no_results_filters else Res.string.docs_search_no_results_hint),
        icon = EdmsIcons.Search,
        actionLabel = if (state.filtered) stringResource(Res.string.docs_search_clear_filters) else null,
        onAction = if (state.filtered) ({ onAction(SearchAction.ClearFilters) }) else null,
    )
}

@Composable
private fun ResultList(found: SearchResults, bottom: Dp, onAction: (SearchAction) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = bottom + EdmsTheme.spacing.lg)) {
        if (found.folders.isNotEmpty()) item(key = "h-folders") { Heading(stringResource(Res.string.docs_section_folders)) }
        items(found.folders, key = { "d-" + it.folder.id.value }) { hit ->
            HitRow(
                title = highlight(hit.folder.name, hit.nameMatches),
                subtitle = AnnotatedString(hit.path),
                meta = null,
                leading = { FolderIcon(hit.folder.id.value, size = 40.dp) },
                onClick = { onAction(SearchAction.OpenFolder(hit.folder.id)) },
            )
        }
        if (found.files.isNotEmpty()) item(key = "h-files") { Heading(stringResource(Res.string.docs_section_files)) }
        items(found.files, key = { "f-" + it.file.id.value }) { hit ->
            HitRow(
                title = highlight(hit.file.name, hit.nameMatches),
                subtitle = AnnotatedString(hit.path),
                meta = null,
                leading = { FileIcon(hit.file.kind.toUi()) },
                onClick = { onAction(SearchAction.OpenFile(hit.file.id)) },
            )
        }
        if (found.textHits.isNotEmpty()) item(key = "h-text") { Heading(stringResource(Res.string.docs_section_text)) }
        items(found.textHits, key = { "t-" + it.file.id.value + "-" + it.page + "-" + it.snippet.hashCode() }) { hit ->
            HitRow(
                title = AnnotatedString(hit.file.name),
                subtitle = highlight(hit.snippet, hit.snippetMatches),
                meta = stringResource(Res.string.docs_search_text_page, hit.page, hit.path),
                leading = { FileIcon(hit.file.kind.toUi()) },
                onClick = { onAction(SearchAction.OpenText(hit.file.id)) },
            )
        }
    }
}

@Composable
private fun Heading(text: String) = SectionHeader(text, Modifier.padding(horizontal = EdmsTheme.spacing.lg))

/** Bold with a tinted background where the match is, so it reads without colour alone. */
@Composable
private fun highlight(text: String, ranges: List<IntRange>): AnnotatedString {
    val style = SpanStyle(fontWeight = FontWeight.Bold, background = EdmsTheme.colors.primaryContainer, color = EdmsTheme.colors.onPrimaryContainer)
    return buildAnnotatedString {
        append(text)
        ranges.forEach { range ->
            val start = range.first.coerceIn(0, text.length)
            val end = (range.last + 1).coerceIn(start, text.length)
            if (end > start) addStyle(style, start, end)
        }
    }
}

@Composable
private fun HitRow(
    title: AnnotatedString,
    subtitle: AnnotatedString?,
    meta: String?,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val colors = EdmsTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = EdmsTheme.typography.body, color = colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = EdmsTheme.typography.bodySmall, color = colors.textMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (meta != null) Text(meta, style = EdmsTheme.typography.label, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
