package com.edmsplus.mobile.feature.messages

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.domain.messages.ConversationKind
import com.edmsplus.mobile.feature.messages.info.ConversationInfoAction
import com.edmsplus.mobile.feature.messages.info.ConversationInfoEffect
import com.edmsplus.mobile.feature.messages.info.ConversationInfoViewModel
import com.edmsplus.mobile.feature.messages.info.InfoDialog
import com.edmsplus.mobile.feature.messages.info.InfoNotice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class ConversationInfoViewModelTest : MainDispatcherTest() {
    private fun viewModel(repo: FakeConversations) =
        ConversationInfoViewModel(GROUP_ID, repo, FakeDirectory(), FakeSession())

    @Test
    fun `leaving asks first and then closes, keeping the last content on screen`() = runTest {
        val repo = FakeConversations()
        val vm = viewModel(repo)
        vm.onAction(ConversationInfoAction.ConfirmLeave)
        assertTrue(repo.left.isEmpty())
        vm.onAction(ConversationInfoAction.RequestLeave)
        assertEquals(InfoDialog.ConfirmLeave, vm.state.value.dialog)
        vm.effects.test {
            vm.onAction(ConversationInfoAction.ConfirmLeave)
            assertEquals(ConversationInfoEffect.Left, awaitItem())
        }
        assertEquals(listOf(GROUP_ID), repo.left)
        assertEquals("Office move", vm.state.value.content.contentOrNull()?.title)
    }

    @Test
    fun `direct chats cannot be left or renamed`() = runTest {
        val vm = viewModel(FakeConversations(listOf(conversation(kind = ConversationKind.DIRECT))))
        vm.onAction(ConversationInfoAction.RequestLeave)
        vm.onAction(ConversationInfoAction.OpenRename)
        assertEquals(InfoDialog.None, vm.state.value.dialog)
    }

    @Test
    fun `a blank new name is refused and a good one is saved`() = runTest {
        val repo = FakeConversations()
        val vm = viewModel(repo)
        vm.onAction(ConversationInfoAction.OpenRename)
        vm.onAction(ConversationInfoAction.RenameChanged("  "))
        vm.onAction(ConversationInfoAction.ConfirmRename)
        assertEquals(InfoDialog.Rename("  ", showError = true), vm.state.value.dialog)
        vm.onAction(ConversationInfoAction.RenameChanged("Move day"))
        vm.onAction(ConversationInfoAction.ConfirmRename)
        assertEquals(listOf("Move day"), repo.renamed)
        assertEquals("Move day", vm.state.value.content.contentOrNull()?.title)
    }

    @Test
    fun `only people outside the group can be added, and members can be removed`() = runTest {
        val repo = FakeConversations()
        val vm = viewModel(repo)
        assertEquals(LoadState.Content(listOf(SAM)), vm.state.value.addable)
        vm.onAction(ConversationInfoAction.OpenAddMembers)
        vm.onAction(ConversationInfoAction.AddSelectionChanged(setOf(SAM.userNo)))
        vm.onAction(ConversationInfoAction.ConfirmAddMembers)
        assertEquals(listOf(listOf(SAM.userNo)), repo.added)
        vm.onAction(ConversationInfoAction.RequestRemove(PRIYA))
        vm.onAction(ConversationInfoAction.ConfirmRemove)
        assertEquals(listOf(PRIYA.userNo), repo.removed)
    }

    @Test
    fun `muting reports success and a failure reports the error`() = runTest {
        val repo = FakeConversations()
        val vm = viewModel(repo)
        vm.effects.test {
            vm.onAction(ConversationInfoAction.SetMuted(true))
            assertEquals(ConversationInfoEffect.Notice(InfoNotice.Muted), awaitItem())
            repo.error = DataError.Offline
            vm.onAction(ConversationInfoAction.SetMuted(false))
            assertEquals(ConversationInfoEffect.ShowError(DataError.Offline), awaitItem())
        }
        assertEquals(true, vm.state.value.content.contentOrNull()?.muted)
    }
}
