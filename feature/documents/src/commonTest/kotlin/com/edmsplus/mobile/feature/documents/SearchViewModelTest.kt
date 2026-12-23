@file:OptIn(ExperimentalCoroutinesApi::class)

package com.edmsplus.mobile.feature.documents

import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.documents.SearchKind
import com.edmsplus.mobile.core.domain.documents.SearchScope
import com.edmsplus.mobile.feature.documents.search.SearchAction
import com.edmsplus.mobile.feature.documents.search.SearchViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

internal class SearchViewModelTest : MainDispatcherTest() {
    private val repo = FakeSearchRepository()
    private fun viewModel() = SearchViewModel(repo)

    @Test
    fun nothingIsSearchedBeforeTyping() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        assertTrue(repo.calls.isEmpty())
        assertNull(vm.state.value.results)
    }

    @Test
    fun typingWaitsThreeHundredMillisecondsAndSearchesOnlyOnce() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        vm.onAction(SearchAction.QueryChanged("bud"))
        advanceTimeBy(200)
        vm.onAction(SearchAction.QueryChanged("budget"))
        advanceTimeBy(299)
        runCurrent()
        assertTrue(repo.calls.isEmpty())

        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf("budget"), repo.calls.map { it.query })
        assertIs<LoadState.Content<*>>(vm.state.value.results)
    }

    @Test
    fun changingAChipSearchesAgainWithTheFilters() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        vm.onAction(SearchAction.QueryChanged("policy"))
        advanceTimeBy(400)
        vm.onAction(SearchAction.ScopeChanged(SearchScope.TEXT))
        vm.onAction(SearchAction.KindChanged(SearchKind.PDF))
        advanceUntilIdle()
        val last = repo.calls.last()
        assertEquals(SearchScope.TEXT, last.scope)
        assertEquals(SearchKind.PDF, last.kind)
        assertEquals("policy", last.query)
    }

    @Test
    fun clearingTheQueryReturnsToRecentSearches() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        vm.onAction(SearchAction.QueryChanged("policy"))
        advanceUntilIdle()
        vm.onAction(SearchAction.QueryChanged(""))
        advanceUntilIdle()
        assertNull(vm.state.value.results)
        assertTrue(!vm.state.value.hasQuery)
    }

    @Test
    fun recentSearchesCanBeRemovedOneByOneOrCleared() = runTest(dispatcher) {
        repo.recents.value = listOf("alpha", "beta")
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(listOf("alpha", "beta"), vm.state.value.recent)

        vm.onAction(SearchAction.RemoveRecent("alpha"))
        advanceUntilIdle()
        assertEquals(listOf("beta"), vm.state.value.recent)

        vm.onAction(SearchAction.ClearRecent)
        advanceUntilIdle()
        assertTrue(vm.state.value.recent.isEmpty())
    }

    @Test
    fun submittingRemembersTheSearch() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        vm.onAction(SearchAction.QueryChanged("  lease  "))
        vm.onAction(SearchAction.Submit)
        advanceUntilIdle()
        assertEquals(listOf("lease"), vm.state.value.recent)
    }

    @Test
    fun clearFiltersGoesBackToEverything() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        vm.onAction(SearchAction.ScopeChanged(SearchScope.FILES))
        vm.onAction(SearchAction.KindChanged(SearchKind.WORD))
        assertTrue(vm.state.value.filtered)
        vm.onAction(SearchAction.ClearFilters)
        assertTrue(!vm.state.value.filtered)
    }
}
