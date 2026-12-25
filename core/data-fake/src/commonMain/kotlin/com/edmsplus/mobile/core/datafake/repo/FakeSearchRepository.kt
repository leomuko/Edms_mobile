package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.SampleContent
import com.edmsplus.mobile.core.datafake.store.WorkspaceData
import com.edmsplus.mobile.core.datafake.store.pathString
import com.edmsplus.mobile.core.datafake.store.withCount
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.FileHit
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.documents.FolderHit
import com.edmsplus.mobile.core.domain.documents.SearchKind
import com.edmsplus.mobile.core.domain.documents.SearchRepository
import com.edmsplus.mobile.core.domain.documents.SearchResults
import com.edmsplus.mobile.core.domain.documents.SearchScope
import com.edmsplus.mobile.core.domain.documents.TextHit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class FakeSearchRepository(private val store: FakeStore) : SearchRepository {
    override fun search(query: String, scope: SearchScope, kind: SearchKind): Flow<LoadState<SearchResults>> {
        val q = query.trim()
        val none = SearchResults(q, emptyList(), emptyList(), emptyList())
        return store.observe(empty = none) { w -> if (q.isEmpty()) none else run(w.ws, q, scope, kind) }
    }

    private fun run(ws: WorkspaceData, q: String, scope: SearchScope, kind: SearchKind): SearchResults {
        fun kindOk(k: FileKind) = when (kind) {
            SearchKind.ANY -> true
            SearchKind.PDF -> k == FileKind.PDF
            SearchKind.WORD -> k == FileKind.WORD
            SearchKind.EXCEL -> k == FileKind.EXCEL
            SearchKind.IMAGE -> k == FileKind.IMAGE
        }
        val inTree = ws.files.filter { it.folderId != null && kindOk(it.kind) }
        val folders = if (kind == SearchKind.ANY && (scope == SearchScope.ALL || scope == SearchScope.FOLDERS)) {
            ws.folders.filter { it.id != FolderId.Root }.mapNotNull { f ->
                matches(f.name, q).takeIf { it.isNotEmpty() }?.let { FolderHit(ws.withCount(f), ws.pathString(f.parentId ?: FolderId.Root), it) }
            }.sortedBy { it.folder.name.lowercase() }
        } else emptyList()
        val files = if (scope == SearchScope.ALL || scope == SearchScope.FILES) {
            inTree.mapNotNull { f -> matches(f.name, q).takeIf { it.isNotEmpty() }?.let { FileHit(f, ws.pathString(f.folderId ?: FolderId.Root), it) } }.sortedBy { it.file.name.lowercase() }
        } else emptyList()
        val text = if (scope == SearchScope.ALL || scope == SearchScope.TEXT) {
            inTree.flatMap { f ->
                SampleContent.pages(f).mapIndexedNotNull { i, page ->
                    val at = page.indexOf(q, ignoreCase = true)
                    if (at < 0) null else snippet(page, at, q.length).let { (s, start) -> TextHit(f, ws.pathString(f.folderId ?: FolderId.Root), i + 1, s, matches(s, q).ifEmpty { listOf(start until start + q.length) }) }
                }
            }
        } else emptyList()
        return SearchResults(q, folders, files, text)
    }

    private fun matches(text: String, q: String): List<IntRange> {
        val out = mutableListOf<IntRange>()
        var from = 0
        while (true) {
            val at = text.indexOf(q, from, ignoreCase = true)
            if (at < 0) return out
            out += at until at + q.length
            from = at + q.length
        }
    }

    private fun snippet(page: String, at: Int, length: Int): Pair<String, Int> {
        val start = (at - 40).coerceAtLeast(0)
        val end = (at + length + 60).coerceAtMost(page.length)
        val prefix = if (start > 0) "..." else ""
        val text = prefix + page.substring(start, end).trim() + if (end < page.length) "..." else ""
        return text to (prefix.length + (at - start))
    }

    override fun recentSearches(): Flow<List<String>> = store.world.map { it.ws.recentSearches }

    override suspend fun addRecent(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        store.updateWs { it.copy(recentSearches = (listOf(q) + it.recentSearches.filterNot { r -> r.equals(q, true) }).take(10)) }
    }

    override suspend fun removeRecent(query: String) = store.updateWs { it.copy(recentSearches = it.recentSearches.filterNot { r -> r == query }) }

    override suspend fun clearRecent() = store.updateWs { it.copy(recentSearches = emptyList()) }
}
