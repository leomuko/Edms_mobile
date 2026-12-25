package com.edmsplus.mobile.feature.home.needsaction

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.home.ActionBucket
import com.edmsplus.mobile.core.domain.home.NeedsActionKind
import com.edmsplus.mobile.core.domain.home.NeedsActionList
import com.edmsplus.mobile.core.navigation.WorkflowDetail
import com.edmsplus.mobile.feature.home.FakeHomeRepository
import com.edmsplus.mobile.feature.home.MainDispatcherTest
import com.edmsplus.mobile.feature.home.needsActionItem
import com.edmsplus.mobile.feature.home.needsActionList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone

internal class NeedsActionViewModelTest : MainDispatcherTest() {
    private val home = FakeHomeRepository()

    @Test
    fun groupsAreOrderedOverdueTodayLaterAndEmptyOnesLeftOut() {
        val items = listOf(
            needsActionItem("later", ActionBucket.LATER),
            needsActionItem("overdue", ActionBucket.OVERDUE),
            needsActionItem("later2", ActionBucket.LATER),
        )
        val groups = items.groupedByBucket(Instant.fromEpochSeconds(0))
        assertEquals(listOf(ActionBucket.OVERDUE, ActionBucket.LATER), groups.map { it.bucket })
        assertEquals(listOf("later", "later2"), groups.last().items.map { it.key })
    }

    @Test
    fun anItemMovesToOverdueWhenItsDeadlinePassesWithoutReloading() = runTest(dispatcher) {
        var now = Instant.parse("2026-12-23T10:00:00Z")
        val clock = object : Clock {
            override fun now() = now
        }
        val due = needsActionItem("a").copy(dueAt = Instant.parse("2026-12-23T10:00:30Z"))
        home.needsActionFlow.value = LoadState.Content(needsActionList(due))
        val vm = NeedsActionViewModel(home, clock) { TimeZone.UTC }
        advanceUntilIdle()
        assertEquals(ActionBucket.TODAY, vm.state.value.groups.single().bucket)

        now = Instant.parse("2026-12-23T10:01:00Z")
        vm.onAction(NeedsActionAction.Tick)
        assertEquals(ActionBucket.OVERDUE, vm.state.value.groups.single().bucket)
        assertEquals(1, home.needsActionSubscriptions)
    }

    @Test
    fun loadsEveryTypeFirst() = runTest(dispatcher) {
        home.needsActionFlow.value = LoadState.Content(needsActionList(needsActionItem("a"), needsActionItem("b", ActionBucket.OVERDUE)))
        val vm = NeedsActionViewModel(home)
        advanceUntilIdle()

        assertEquals(listOf<NeedsActionKind?>(null), home.requestedKinds)
        assertEquals(listOf(ActionBucket.OVERDUE, ActionBucket.TODAY), vm.state.value.groups.map { it.bucket })
    }

    @Test
    fun changingTheTypeKeepsTheOldListUntilTheNewOneArrives() = runTest(dispatcher) {
        val memos = MutableStateFlow<LoadState<NeedsActionList>>(LoadState.Loading)
        home.needsActionSource = { kind -> if (kind == NeedsActionKind.MEMO) memos else home.needsActionFlow }
        val vm = NeedsActionViewModel(home)
        advanceUntilIdle()
        val all = vm.state.value.list

        vm.onAction(NeedsActionAction.SelectKind(NeedsActionKind.MEMO))
        advanceUntilIdle()
        assertEquals(NeedsActionKind.MEMO, vm.state.value.kind)
        assertEquals(all, vm.state.value.list)

        memos.value = LoadState.Content(needsActionList(needsActionItem("m", kind = NeedsActionKind.MEMO)))
        advanceUntilIdle()
        assertEquals("m", (vm.state.value.list as LoadState.Content).value.items.single().key)
    }

    @Test
    fun failureCanBeRetried() = runTest(dispatcher) {
        home.needsActionFlow.value = LoadState.Failed(DataError.Offline)
        val vm = NeedsActionViewModel(home)
        advanceUntilIdle()
        assertIs<LoadState.Failed>(vm.state.value.list)

        home.needsActionFlow.value = LoadState.Content(needsActionList(needsActionItem("a")))
        vm.onAction(NeedsActionAction.Retry)
        advanceUntilIdle()
        assertIs<LoadState.Content<*>>(vm.state.value.list)
    }

    @Test
    fun openingARowNavigatesToItsTarget() = runTest(dispatcher) {
        val vm = NeedsActionViewModel(home)
        vm.effects.test {
            vm.onAction(NeedsActionAction.Open(needsActionItem("wf-1")))
            assertEquals(NeedsActionEffect.Open(WorkflowDetail("wf-1")), awaitItem())
        }
    }
}
