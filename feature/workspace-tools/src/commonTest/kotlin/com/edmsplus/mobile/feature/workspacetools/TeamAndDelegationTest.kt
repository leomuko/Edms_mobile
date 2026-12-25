package com.edmsplus.mobile.feature.workspacetools

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.tools.DelegateChoice
import com.edmsplus.mobile.core.domain.tools.DelegationDraft
import com.edmsplus.mobile.core.domain.tools.WorkType
import com.edmsplus.mobile.feature.workspacetools.outofoffice.DelegateError
import com.edmsplus.mobile.feature.workspacetools.outofoffice.DelegationRules
import com.edmsplus.mobile.feature.workspacetools.outofoffice.NewDelegationAction
import com.edmsplus.mobile.feature.workspacetools.outofoffice.NewDelegationViewModel
import com.edmsplus.mobile.feature.workspacetools.outofoffice.OutOfOfficeAction
import com.edmsplus.mobile.feature.workspacetools.outofoffice.OutOfOfficeEffect
import com.edmsplus.mobile.feature.workspacetools.outofoffice.OutOfOfficeViewModel
import com.edmsplus.mobile.feature.workspacetools.outofoffice.UntilError
import com.edmsplus.mobile.feature.workspacetools.teams.NewTeamAction
import com.edmsplus.mobile.feature.workspacetools.teams.NewTeamEffect
import com.edmsplus.mobile.feature.workspacetools.teams.NewTeamViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

class TeamAndDelegationTest : ViewModelTestBase() {
    private val now = instant("2026-06-10T08:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }

    private fun draft(until: String?, who: Long = 2) = DelegationDraft(
        DelegateChoice.User(UserNo(who)), WorkType.entries.toSet(), now, until?.let(::instant),
    )

    @Test
    fun youCannotDelegateToYourself() {
        val errors = DelegationRules.validate(draft("2026-06-12T08:00:00Z", who = 1), now, Me.userNo)
        assertEquals(DelegateError.Self, errors.delegate)
    }

    @Test
    fun endMustBeAfterTheStartAndInTheFuture() {
        fun until(value: String?) = DelegationRules.validate(draft(value), now, Me.userNo).until
        assertEquals(UntilError.Missing, until(null))
        assertEquals(UntilError.NotAfterStart, until("2026-06-10T08:00:00Z"))
        assertNull(until("2026-06-11T08:00:00Z"))
        val past = draft("2026-06-09T08:00:00Z").copy(validFrom = instant("2026-06-01T08:00:00Z"))
        assertEquals(UntilError.InThePast, DelegationRules.validate(past, now, Me.userNo).until)
    }

    @Test
    fun invalidDelegationIsNotSentAndAValidOneIs() {
        val repository = FakeDelegations()
        val vm = NewDelegationViewModel(repository, FakeDirectory(), FakeSession(), clock)
        vm.onAction(NewDelegationAction.Create)
        assertEquals(DelegateError.Missing, vm.state.value.errors.delegate)
        assertTrue(repository.created.isEmpty())
        vm.onAction(NewDelegationAction.PersonPicked(Colleague.userNo))
        vm.onAction(NewDelegationAction.FromChanged(instant("2026-07-01T08:00:00Z")))
        vm.onAction(NewDelegationAction.UntilChanged(instant("2026-07-02T08:00:00Z")))
        vm.onAction(NewDelegationAction.Create)
        assertEquals(DelegateChoice.User(Colleague.userNo), repository.created.single().delegate)
    }

    @Test
    fun endingADelegationAsksFirst() = runTest {
        val repository = FakeDelegations()
        val vm = OutOfOfficeViewModel(repository)
        vm.onAction(OutOfOfficeAction.AskEnd(delegation()))
        assertTrue(repository.ended.isEmpty())
        vm.effects.test {
            vm.onAction(OutOfOfficeAction.ConfirmEnd)
            assertEquals(OutOfOfficeEffect.Ended, awaitItem())
        }
        assertEquals(1, repository.ended.size)
    }

    @Test
    fun peopleThatFailToLoadCanBeRetriedForATeam() {
        val directory = FakeDirectory(failure = DataError.Offline)
        val vm = NewTeamViewModel(FakeTeams(), directory, FakeSession())
        assertEquals(LoadState.Failed(DataError.Offline), vm.state.value.people)
        directory.failure = null
        vm.onAction(NewTeamAction.RetryPeople)
        assertEquals(LoadState.Content(listOf(Colleague)), vm.state.value.people)
    }

    @Test
    fun peopleAndRolesThatFailToLoadCanBeRetriedForADelegation() {
        val directory = FakeDirectory(failure = DataError.Forbidden)
        val vm = NewDelegationViewModel(FakeDelegations(), directory, FakeSession())
        assertEquals(LoadState.Failed(DataError.Forbidden), vm.state.value.people)
        assertEquals(LoadState.Failed(DataError.Forbidden), vm.state.value.roles)
        directory.failure = null
        vm.onAction(NewDelegationAction.RetryPeople)
        vm.onAction(NewDelegationAction.RetryRoles)
        assertEquals(LoadState.Content(listOf(Me, Colleague)), vm.state.value.people)
        assertEquals(LoadState.Content(emptyList()), vm.state.value.roles)
    }

    @Test
    fun aTeamNeedsAName() {
        val teams = FakeTeams()
        val vm = NewTeamViewModel(teams, FakeDirectory(), FakeSession())
        vm.onAction(NewTeamAction.NameChanged("   "))
        vm.onAction(NewTeamAction.Create)
        assertTrue(vm.state.value.nameMissing)
        assertTrue(teams.created.isEmpty())
        vm.onAction(NewTeamAction.NameChanged("Close"))
        assertFalse(vm.state.value.nameMissing)
    }

    @Test
    fun creatingATeamTrimsInputAndLeavesTheUserOutOfThePicker() = runTest {
        val teams = FakeTeams()
        val vm = NewTeamViewModel(teams, FakeDirectory(), FakeSession())
        assertEquals(LoadState.Content(listOf(Colleague)), vm.state.value.people)
        vm.onAction(NewTeamAction.NameChanged("  Close  "))
        vm.effects.test {
            vm.onAction(NewTeamAction.Create)
            assertEquals(NewTeamEffect.Created, awaitItem())
        }
        assertEquals("Close", teams.created.single().first)
    }

    @Test
    fun aFailedCreateKeepsTheForm() = runTest {
        val teams = FakeTeams().apply { failNext = DataError.Offline }
        val vm = NewTeamViewModel(teams, FakeDirectory(), FakeSession())
        vm.onAction(NewTeamAction.NameChanged("Close"))
        vm.effects.test {
            vm.onAction(NewTeamAction.Create)
            assertEquals(NewTeamEffect.Failed(DataError.Offline), awaitItem())
        }
        assertEquals("Close", vm.state.value.name)
        assertFalse(vm.state.value.saving)
    }
}
