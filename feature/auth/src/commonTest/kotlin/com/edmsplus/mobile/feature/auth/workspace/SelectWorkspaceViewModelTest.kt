package com.edmsplus.mobile.feature.auth.workspace

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.session.JoinRequestStatus
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.feature.auth.FakeSessionRepository
import com.edmsplus.mobile.feature.auth.FakeWorkspaceRepository
import com.edmsplus.mobile.feature.auth.MainDispatcherTest
import com.edmsplus.mobile.feature.auth.fakeUser
import com.edmsplus.mobile.feature.auth.invitation
import com.edmsplus.mobile.feature.auth.joinRequest
import com.edmsplus.mobile.feature.auth.workspace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

internal class SelectWorkspaceViewModelTest : MainDispatcherTest() {
    private val session = FakeSessionRepository()
    private val repo = FakeWorkspaceRepository()
    private val northwind = workspace(104, "Northwind Holdings")
    private val lakeside = workspace(212, "Lakeside Foundation")

    private fun viewModel(fromSettings: Boolean = false) = SelectWorkspaceViewModel(fromSettings, session, repo)

    @Test
    fun listsAreObservedAndInvitationCountFollowsThem() = runTest(dispatcher) {
        repo.workspaceList.value = LoadState.Content(listOf(northwind, lakeside))
        repo.invitationList.value = LoadState.Content(listOf(invitation("inv-1", "Harbor Trust")))
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(LoadState.Content(listOf(northwind, lakeside)), vm.state.value.organizations)
        assertEquals(1, vm.state.value.invitationCount)

        repo.invitationList.value = LoadState.Content(emptyList())
        advanceUntilIdle()
        assertEquals(0, vm.state.value.invitationCount)
    }

    @Test
    fun failedListCanBeRetried() = runTest(dispatcher) {
        repo.workspaceList.value = LoadState.Failed(DataError.Offline)
        val vm = viewModel()
        advanceUntilIdle()
        assertIs<LoadState.Failed>(vm.state.value.organizations)

        repo.workspaceList.value = LoadState.Content(listOf(northwind))
        vm.onAction(SelectWorkspaceAction.RetryOrganizations)
        advanceUntilIdle()
        assertIs<LoadState.Content<*>>(vm.state.value.organizations)
    }

    @Test
    fun choosingAnOrganizationAfterSignInSelectsItWithoutNavigating() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(SelectWorkspaceAction.Select(northwind))
            assertEquals(northwind.id, vm.state.value.selectingId)
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(listOf(northwind.id), session.selected)
        assertTrue(session.switched.isEmpty())
        assertNull(vm.state.value.selectingId)
    }

    @Test
    fun secondTapWhileSelectingIsIgnored() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(SelectWorkspaceAction.Select(northwind))
        vm.onAction(SelectWorkspaceAction.Select(lakeside))
        advanceUntilIdle()
        assertEquals(listOf(northwind.id), session.selected)
    }

    @Test
    fun switchingFromSettingsSwitchesThenCloses() = runTest(dispatcher) {
        val vm = viewModel(fromSettings = true)
        vm.effects.test {
            vm.onAction(SelectWorkspaceAction.Select(lakeside))
            advanceUntilIdle()
            assertEquals(SelectWorkspaceEffect.Close, awaitItem())
        }
        assertEquals(listOf(lakeside.id), session.switched)
    }

    @Test
    fun choosingTheCurrentWorkspaceFromSettingsJustCloses() = runTest(dispatcher) {
        session.session.value = Session.Active(user = fakeUser(), workspace = northwind)
        val vm = viewModel(fromSettings = true)
        advanceUntilIdle()
        assertEquals(northwind.id, vm.state.value.currentWorkspaceId)

        vm.effects.test {
            vm.onAction(SelectWorkspaceAction.Select(northwind))
            assertEquals(SelectWorkspaceEffect.Close, awaitItem())
        }
        assertTrue(session.switched.isEmpty())
    }

    @Test
    fun failedSelectionShowsTheErrorAndFreesTheCards() = runTest(dispatcher) {
        session.selectResult = DataResult.Failure(DataError.Offline)
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(SelectWorkspaceAction.Select(northwind))
            advanceUntilIdle()
            val effect = awaitItem()
            assertEquals(SelectWorkspaceEffect.Show(WorkspaceMessage.Failed(DataError.Offline)), effect)
        }
        assertNull(vm.state.value.selectingId)
    }

    @Test
    fun acceptingAnInvitationJoinsAndReturnsToOrganizations() = runTest(dispatcher) {
        val invite = invitation("inv-harbor", "Harbor Trust")
        val vm = viewModel()
        vm.onAction(SelectWorkspaceAction.SelectTab(WorkspaceTab.Invitations))
        vm.effects.test {
            vm.onAction(SelectWorkspaceAction.Accept(invite))
            advanceUntilIdle()
            assertEquals(SelectWorkspaceEffect.Show(WorkspaceMessage.Joined("Harbor Trust")), awaitItem())
        }
        assertEquals(WorkspaceTab.Organizations, vm.state.value.tab)
        assertEquals(listOf(invite.id), repo.accepted)
    }

    @Test
    fun decliningNeedsConfirmation() = runTest(dispatcher) {
        val invite = invitation("inv-harbor", "Harbor Trust")
        val vm = viewModel()
        vm.onAction(SelectWorkspaceAction.AskDecline(invite))
        assertEquals(invite, vm.state.value.declining)
        assertTrue(repo.declined.isEmpty())

        vm.onAction(SelectWorkspaceAction.DismissDecline)
        advanceUntilIdle()
        assertTrue(repo.declined.isEmpty())

        vm.onAction(SelectWorkspaceAction.AskDecline(invite))
        vm.effects.test {
            vm.onAction(SelectWorkspaceAction.ConfirmDecline)
            advanceUntilIdle()
            assertEquals(SelectWorkspaceEffect.Show(WorkspaceMessage.Declined("Harbor Trust")), awaitItem())
        }
        assertEquals(listOf(invite.id), repo.declined)
        assertNull(vm.state.value.declining)
    }

    @Test
    fun joinIdKeepsDigitsOnly() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(SelectWorkspaceAction.JoinIdChanged("5a0-7 x"))
        assertEquals("507", vm.state.value.join.organizationId)
    }

    @Test
    fun emptyJoinIdIsRejected() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(SelectWorkspaceAction.SendJoinRequest)
        assertEquals(JoinError.IdRequired, vm.state.value.join.error)
        assertTrue(repo.joinedRequests.isEmpty())
    }

    @Test
    fun sendingARequestMovesToMyRequestsAndClearsTheForm() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(SelectWorkspaceAction.SelectTab(WorkspaceTab.Join))
        vm.onAction(SelectWorkspaceAction.JoinIdChanged("507"))
        vm.onAction(SelectWorkspaceAction.JoinMessageChanged("  Please add me  "))
        vm.effects.test {
            vm.onAction(SelectWorkspaceAction.SendJoinRequest)
            advanceUntilIdle()
            assertEquals(SelectWorkspaceEffect.Show(WorkspaceMessage.RequestSent), awaitItem())
        }
        assertEquals(listOf(WorkspaceId(507) to "Please add me"), repo.joinedRequests)
        assertEquals(WorkspaceTab.MyRequests, vm.state.value.tab)
        assertEquals(JoinState(), vm.state.value.join)
    }

    @Test
    fun unknownOrganizationShowsNotFoundAndStaysOnJoin() = runTest(dispatcher) {
        repo.requestResult = { DataResult.Failure(DataError.NotFound) }
        val vm = viewModel()
        vm.onAction(SelectWorkspaceAction.SelectTab(WorkspaceTab.Join))
        vm.onAction(SelectWorkspaceAction.JoinIdChanged("999"))
        vm.onAction(SelectWorkspaceAction.SendJoinRequest)
        advanceUntilIdle()

        assertEquals(JoinError.NotFound, vm.state.value.join.error)
        assertEquals(WorkspaceTab.Join, vm.state.value.tab)
        assertEquals("999", vm.state.value.join.organizationId)
    }

    @Test
    fun joiningTwiceSaysWhetherYouAreAMemberOrAlreadyAsked() = runTest(dispatcher) {
        repo.workspaceList.value = LoadState.Content(listOf(workspace(104, "Northwind Holdings")))
        repo.requestResult = { DataResult.Failure(DataError.Conflict) }
        val vm = viewModel()
        advanceUntilIdle()

        vm.onAction(SelectWorkspaceAction.JoinIdChanged("104"))
        vm.onAction(SelectWorkspaceAction.SendJoinRequest)
        advanceUntilIdle()
        assertEquals(JoinError.AlreadyMember, vm.state.value.join.error)

        vm.onAction(SelectWorkspaceAction.JoinIdChanged("507"))
        vm.onAction(SelectWorkspaceAction.SendJoinRequest)
        advanceUntilIdle()
        assertEquals(JoinError.AlreadyRequested, vm.state.value.join.error)
    }

    @Test
    fun cancellingARequestCallsTheRepository() = runTest(dispatcher) {
        val request = joinRequest(WorkspaceId(507), JoinRequestStatus.PENDING)
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(SelectWorkspaceAction.CancelRequest(request))
            advanceUntilIdle()
            assertEquals(SelectWorkspaceEffect.Show(WorkspaceMessage.RequestCancelled), awaitItem())
        }
        assertEquals(listOf(request.id), repo.cancelled)
    }

    @Test
    fun createOrganizationValidatesTheName() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(SelectWorkspaceAction.OpenCreateSheet)
        vm.onAction(SelectWorkspaceAction.CreateOrganization)
        assertEquals(NameError.Required, vm.state.value.createSheet?.error)

        vm.onAction(SelectWorkspaceAction.CreateNameChanged("A"))
        vm.onAction(SelectWorkspaceAction.CreateOrganization)
        assertEquals(NameError.TooShort, vm.state.value.createSheet?.error)

        vm.onAction(SelectWorkspaceAction.CreateNameChanged("x".repeat(81)))
        vm.onAction(SelectWorkspaceAction.CreateOrganization)
        assertEquals(NameError.TooLong, vm.state.value.createSheet?.error)
    }

    @Test
    fun createOrganizationClosesTheSheetAndConfirms() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(SelectWorkspaceAction.OpenCreateSheet)
        vm.onAction(SelectWorkspaceAction.CreateNameChanged("Greenfield Trust"))
        vm.effects.test {
            vm.onAction(SelectWorkspaceAction.CreateOrganization)
            advanceUntilIdle()
            assertEquals(SelectWorkspaceEffect.Show(WorkspaceMessage.Created("Greenfield Trust")), awaitItem())
        }
        assertNull(vm.state.value.createSheet)
    }

    @Test
    fun signOutCallsTheRepositoryOnce() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(SelectWorkspaceAction.SignOut)
        vm.onAction(SelectWorkspaceAction.SignOut)
        advanceUntilIdle()
        assertEquals(1, session.signOutCalls)
    }
}
