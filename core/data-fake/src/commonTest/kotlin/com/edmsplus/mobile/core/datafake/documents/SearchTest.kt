package com.edmsplus.mobile.core.datafake.documents

import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.documents.SearchKind
import com.edmsplus.mobile.core.domain.documents.SearchScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class SearchTest {
    @Test
    fun `a name search finds files and folders and marks the match`() = runTest {
        val env = Env(this, backgroundScope)
        val results = env.search.search("budget").content()
        assertTrue(results.files.any { it.file.name.startsWith("FY2026 Operating Budget") })
        assertTrue(results.folders.any { it.folder.name == "Budgets" && it.path == "Finance" })
        val hit = results.files.first { it.file.name == "Budget Approval Matrix.pdf" }
        assertEquals(listOf(0..5), hit.nameMatches)
        assertTrue(results.files.none { it.file.folderId == null })
    }

    @Test
    fun `scopes and kinds narrow the results`() = runTest {
        val env = Env(this, backgroundScope)
        assertTrue(env.search.search("budget", SearchScope.FILES).content().folders.isEmpty())
        assertTrue(env.search.search("budget", SearchScope.FOLDERS).content().files.isEmpty())
        val excel = env.search.search("budget", kind = SearchKind.EXCEL).content()
        assertTrue(excel.files.isNotEmpty() && excel.files.all { it.file.kind == FileKind.EXCEL })
        assertTrue(excel.folders.isEmpty())
    }

    @Test
    fun `text search returns page and snippet from the policy`() = runTest {
        val env = Env(this, backgroundScope)
        val hits = env.search.search("allowance", SearchScope.TEXT).content().textHits
        val hit = hits.first { it.file.id.value == "file-travel-policy" && it.page == 3 }
        assertTrue(hit.snippet.contains("allowance", ignoreCase = true))
        assertTrue(hit.snippetMatches.isNotEmpty())
        assertTrue(hit.snippetMatches.all { hit.snippet.substring(it).equals("allowance", ignoreCase = true) })
    }

    @Test
    fun `blank and unmatched queries are empty and recent searches are kept newest first`() = runTest {
        val env = Env(this, backgroundScope)
        assertTrue(env.search.search("  ").content().isEmpty)
        assertTrue(env.search.search("zzzzqqqq").content().isEmpty)
        env.search.addRecent("lease")
        env.search.addRecent("Budget")
        assertEquals(listOf("Budget", "lease", "bluewater", "policy"), env.search.recentSearches().first())
        env.search.removeRecent("lease")
        env.search.clearRecent()
        assertTrue(env.search.recentSearches().first().isEmpty())
    }
}
