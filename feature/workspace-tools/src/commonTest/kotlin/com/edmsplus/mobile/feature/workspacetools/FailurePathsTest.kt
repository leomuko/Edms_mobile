package com.edmsplus.mobile.feature.workspacetools

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.feature.workspacetools.assistant.AssistantAction
import com.edmsplus.mobile.feature.workspacetools.assistant.AssistantViewModel
import com.edmsplus.mobile.feature.workspacetools.outofoffice.DelegationRules
import com.edmsplus.mobile.feature.workspacetools.outofoffice.NewDelegationAction
import com.edmsplus.mobile.feature.workspacetools.outofoffice.NewDelegationEffect
import com.edmsplus.mobile.feature.workspacetools.outofoffice.NewDelegationViewModel
import com.edmsplus.mobile.feature.workspacetools.outofoffice.OutOfOfficeAction
import com.edmsplus.mobile.feature.workspacetools.outofoffice.OutOfOfficeEffect
import com.edmsplus.mobile.feature.workspacetools.outofoffice.OutOfOfficeViewModel
import com.edmsplus.mobile.feature.workspacetools.recyclebin.BinRules
import com.edmsplus.mobile.feature.workspacetools.recyclebin.RecycleBinAction
import com.edmsplus.mobile.feature.workspacetools.recyclebin.RecycleBinViewModel
import com.edmsplus.mobile.feature.workspacetools.teams.NewTeamAction
import com.edmsplus.mobile.feature.workspacetools.teams.NewTeamEffect
import com.edmsplus.mobile.feature.workspacetools.teams.NewTeamViewModel
import com.edmsplus.mobile.feature.workspacetools.teams.TeamDetailViewModel
import com.edmsplus.mobile.feature.workspacetools.teams.TeamsViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest

class FailurePathsTest : ViewModelTestBase() {
    private val offline = LoadState.Failed(DataError.Offline)
    private val clock = object : Clock {
        override fun now(): Instant = instant("2026-06-10T08:00:00Z")
    }

    /** A form filled in for July, clear of the seeded delegation of 1 to 20 June. */
    private fun filledDelegation(repository: FakeDelegations) =
        NewDelegationViewModel(repository, FakeDirectory(), FakeSession(), clock).apply {
            onAction(NewDelegationAction.PersonPicked(Colleague.userNo))
            onAction(NewDelegationAction.FromChanged(instant("2026-07-01T08:00:00Z")))
            onAction(NewDelegationAction.UntilChanged(instant("2026-07-05T08:00:00Z")))
            onAction(NewDelegationAction.NoteChanged("Leave"))
        }

    @Test
    fun overlappingDelegationIsRefusedAndNamesTheExistingOne() {
        val repository = FakeDelegations()
        val vm = filledDelegation(repository)
        vm.onAction(NewDelegationAction.FromChanged(instant("2026-06-19T08:00:00Z")))
        vm.onAction(NewDelegationAction.Create)
        assertEquals(delegation(), vm.state.value.errors.overlaps)
        assertTrue(repository.created.isEmpty())
        assertFalse(vm.state.value.saving)
        vm.onAction(NewDelegationAction.FromChanged(instant("2026-07-01T08:00:00Z")))
        assertNull(vm.state.value.errors.overlaps)
    }

    @Test
    fun periodsThatOnlyTouchDoNotOverlap() {
        val existing = listOf(delegation())
        val end = delegation().validUntil
        assertNull(DelegationRules.overlapping(end, instant("2026-06-25T08:00:00Z"), existing))
        assertNotNull(DelegationRules.overlapping(instant("2026-05-01T00:00:00Z"), end, existing))
    }

    @Test
    fun failedDelegationSaveKeepsTheForm() = runTest {
        val repository = FakeDelegations().apply { failNext = DataError.Offline }
        val vm = filledDelegation(repository)
        vm.effects.test {
            vm.onAction(NewDelegationAction.Create)
            assertEquals(NewDelegationEffect.Failed(DataError.Offline), awaitItem())
        }
        assertEquals("Leave", vm.state.value.note)
        assertFalse(vm.state.value.saving)
    }

    @Test
    fun nothingIsCreatedWhenExistingDelegationsCannotBeRead() = runTest {
        val repository = FakeDelegations().apply { loadError = DataError.Offline }
        val vm = filledDelegation(repository)
        vm.effects.test {
            vm.onAction(NewDelegationAction.Create)
            assertEquals(NewDelegationEffect.Failed(DataError.Offline), awaitItem())
            repository.loadError = null
            vm.onAction(NewDelegationAction.Create)
            assertEquals(NewDelegationEffect.Created, awaitItem())
        }
        assertEquals(1, repository.created.size)
    }

    @Test
    fun creatingADelegationTwiceCreatesOnce() {
        val gate = CompletableDeferred<Unit>()
        val repository = FakeDelegations().apply { this.gate = gate }
        val vm = filledDelegation(repository)
        vm.onAction(NewDelegationAction.Create)
        vm.onAction(NewDelegationAction.Create)
        gate.complete(Unit)
        assertEquals(1, repository.created.size)
    }

    @Test
    fun delegationDiscardGuard() = runTest {
        val vm = filledDelegation(FakeDelegations())
        vm.effects.test {
            vm.onAction(NewDelegationAction.Back)
            assertTrue(vm.state.value.confirmingDiscard)
            vm.onAction(NewDelegationAction.KeepEditing)
            expectNoEvents()
            vm.onAction(NewDelegationAction.ConfirmDiscard)
            assertEquals(NewDelegationEffect.Close, awaitItem())
        }
    }

    @Test
    fun outOfOfficeLoadFailureCanBeRetried() {
        val repository = FakeDelegations().apply { loadError = DataError.Offline }
        val vm = OutOfOfficeViewModel(repository)
        assertEquals(offline, vm.state.value.delegations)
        repository.loadError = null
        vm.onAction(OutOfOfficeAction.Retry)
        assertIs<LoadState.Content<*>>(vm.state.value.delegations)
    }

    @Test
    fun failedEndIsReported() = runTest {
        val vm = OutOfOfficeViewModel(FakeDelegations().apply { failNext = DataError.Offline })
        vm.effects.test {
            vm.onAction(OutOfOfficeAction.AskEnd(delegation()))
            vm.onAction(OutOfOfficeAction.ConfirmEnd)
            assertEquals(OutOfOfficeEffect.Failed(DataError.Offline), awaitItem())
        }
        assertFalse(vm.state.value.busy)
    }

    @Test
    fun confirmingTheEndTwiceEndsOnce() {
        val gate = CompletableDeferred<Unit>()
        val repository = FakeDelegations().apply { this.gate = gate }
        val vm = OutOfOfficeViewModel(repository)
        vm.onAction(OutOfOfficeAction.AskEnd(delegation()))
        vm.onAction(OutOfOfficeAction.ConfirmEnd)
        vm.onAction(OutOfOfficeAction.AskEnd(delegation()))
        vm.onAction(OutOfOfficeAction.ConfirmEnd)
        gate.complete(Unit)
        assertEquals(1, repository.ended.size)
    }

    @Test
    fun teamListAndDetailLoadFailuresCanBeRetried() {
        val teams = FakeTeams().apply { loadError = DataError.Offline }
        val list = TeamsViewModel(teams)
        val detail = TeamDetailViewModel("t", teams)
        assertEquals(offline, list.state.value)
        assertEquals(offline, detail.state.value)
        teams.loadError = null
        list.retry()
        detail.retry()
        assertIs<LoadState.Content<*>>(list.state.value)
        assertIs<LoadState.Content<*>>(detail.state.value)
    }

    @Test
    fun creatingATeamTwiceCreatesOnce() {
        val gate = CompletableDeferred<Unit>()
        val teams = FakeTeams().apply { this.gate = gate }
        val vm = NewTeamViewModel(teams, FakeDirectory(), FakeSession())
        vm.onAction(NewTeamAction.NameChanged("Close"))
        vm.onAction(NewTeamAction.Create)
        vm.onAction(NewTeamAction.Create)
        gate.complete(Unit)
        assertEquals(1, teams.created.size)
    }

    @Test
    fun teamDiscardGuard() = runTest {
        val vm = NewTeamViewModel(FakeTeams(), FakeDirectory(), FakeSession())
        vm.effects.test {
            vm.onAction(NewTeamAction.NameChanged("Close"))
            vm.onAction(NewTeamAction.Back)
            assertTrue(vm.state.value.confirmingDiscard)
            vm.onAction(NewTeamAction.KeepEditing)
            expectNoEvents()
            vm.onAction(NewTeamAction.ConfirmDiscard)
            assertEquals(NewTeamEffect.Close, awaitItem())
        }
    }

    @Test
    fun recycleBinLoadFailureCanBeRetried() {
        val bin = FakeBin(listOf(deletedItem("a"))).apply { loadError = DataError.Offline }
        val vm = RecycleBinViewModel(bin)
        assertEquals(offline, vm.state.value.items)
        bin.loadError = null
        vm.onAction(RecycleBinAction.Retry)
        assertIs<LoadState.Content<*>>(vm.state.value.items)
    }

    @Test
    fun restoringTwiceRestoresOnce() {
        val gate = CompletableDeferred<Unit>()
        val item = deletedItem("a")
        val bin = FakeBin(listOf(item)).apply { this.gate = gate }
        val vm = RecycleBinViewModel(bin)
        vm.onAction(RecycleBinAction.Restore(item))
        vm.onAction(RecycleBinAction.Restore(item))
        gate.complete(Unit)
        assertEquals(1, bin.restored.size)
    }

    @Test
    fun folderDeleteWordIgnoresCaseAndSpaces() {
        assertTrue(BinRules.confirmsFolderDelete("  DeLeTe "))
        assertFalse(BinRules.confirmsFolderDelete("remove"))
    }

    @Test
    fun aFailedSuggestionStopsWaiting() {
        val vm = AssistantViewModel(FakeAssistant().apply { failNext = DataError.Offline })
        vm.onAction(AssistantAction.Ask("What is due?"))
        assertFalse(vm.state.value.asking)
        assertEquals("", vm.state.value.input)
    }
}
