package com.edmsplus.mobile.feature.workspacetools

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.domain.tools.Protection
import com.edmsplus.mobile.feature.workspacetools.assistant.AssistantAction
import com.edmsplus.mobile.feature.workspacetools.assistant.AssistantEffect
import com.edmsplus.mobile.feature.workspacetools.assistant.AssistantViewModel
import com.edmsplus.mobile.feature.workspacetools.recyclebin.BinRules
import com.edmsplus.mobile.feature.workspacetools.recyclebin.RecycleBinAction
import com.edmsplus.mobile.feature.workspacetools.recyclebin.RecycleBinEffect
import com.edmsplus.mobile.feature.workspacetools.recyclebin.RecycleBinViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest

class BinAndAssistantTest : ViewModelTestBase() {
    @Test
    fun protectedItemsAreNeverDeletedForGood() {
        val held = deletedItem("held", Protection.LegalHold("LH-1"))
        val bin = FakeBin(listOf(held))
        val vm = RecycleBinViewModel(bin)
        vm.onAction(RecycleBinAction.AskDelete(held))
        vm.onAction(RecycleBinAction.ConfirmDelete)
        assertNull(vm.state.value.pendingDelete)
        assertTrue(bin.deleted.isEmpty())
    }

    @Test
    fun permanentDeleteWaitsForConfirmation() = runTest {
        val item = deletedItem("a")
        val bin = FakeBin(listOf(item))
        val vm = RecycleBinViewModel(bin)
        vm.onAction(RecycleBinAction.AskDelete(item))
        assertTrue(bin.deleted.isEmpty())
        vm.effects.test {
            vm.onAction(RecycleBinAction.ConfirmDelete)
            assertEquals(RecycleBinEffect.Deleted("Item a"), awaitItem())
        }
        assertEquals(listOf(item.id), bin.deleted)
    }

    @Test
    fun restoreReportsSuccessAndFailure() = runTest {
        val item = deletedItem("a")
        val bin = FakeBin(listOf(item)).apply { failNext = DataError.Offline }
        val vm = RecycleBinViewModel(bin)
        vm.effects.test {
            vm.onAction(RecycleBinAction.Restore(item))
            assertEquals(RecycleBinEffect.Failed(DataError.Offline), awaitItem())
            vm.onAction(RecycleBinAction.Restore(item))
            assertEquals(RecycleBinEffect.Restored("Item a"), awaitItem())
        }
        assertTrue(vm.state.value.busy.isEmpty())
    }

    @Test
    fun aPartDayCountsAsADayLeft() {
        val now = instant("2026-06-01T00:00:00Z")
        assertEquals(2, BinRules.daysLeft(instant("2026-06-02T01:00:00Z"), now))
        assertEquals(0, BinRules.daysLeft(instant("2026-05-01T00:00:00Z"), now))
    }

    @Test
    fun stopKeepsThePartialAnswer() {
        val assistant = FakeAssistant()
        val vm = AssistantViewModel(assistant)
        vm.onAction(AssistantAction.InputChanged("What is due?"))
        vm.onAction(AssistantAction.Send)
        assertTrue(vm.state.value.asking)
        assertEquals("", vm.state.value.input)
        vm.onAction(AssistantAction.Ask("Another"))
        assertEquals(listOf("What is due?"), assistant.asked)
        vm.onAction(AssistantAction.Stop)
        assertFalse(vm.state.value.asking)
        assertEquals("Half", vm.state.value.messages.single().text)
        assertFalse(vm.state.value.messages.single().streaming)
    }

    @Test
    fun newConversationAsksFirstAndStopsTheAnswer() {
        val assistant = FakeAssistant()
        val vm = AssistantViewModel(assistant)
        vm.onAction(AssistantAction.AskClear)
        assertFalse(vm.state.value.confirmingClear)
        vm.onAction(AssistantAction.Ask("What is due?"))
        vm.onAction(AssistantAction.AskClear)
        assertTrue(vm.state.value.confirmingClear)
        assertTrue(vm.state.value.messages.isNotEmpty())
        vm.onAction(AssistantAction.ConfirmClear)
        assertTrue(vm.state.value.messages.isEmpty())
        assertFalse(vm.state.value.asking)
    }

    @Test
    fun aFailedQuestionIsGivenBack() = runTest {
        val assistant = FakeAssistant().apply { failNext = DataError.Offline }
        val vm = AssistantViewModel(assistant)
        vm.onAction(AssistantAction.InputChanged("Hello"))
        vm.effects.test {
            vm.onAction(AssistantAction.Send)
            assertEquals(AssistantEffect.Failed(DataError.Offline), awaitItem())
        }
        assertEquals("Hello", vm.state.value.input)
    }

    @Test
    fun aQuestionStoppedBeforeItArrivesIsGivenBack() {
        val vm = AssistantViewModel(FakeAssistant().apply { arrives = CompletableDeferred() })
        vm.onAction(AssistantAction.InputChanged("What is due?"))
        vm.onAction(AssistantAction.Send)
        assertEquals("What is due?", vm.state.value.pending)
        vm.onAction(AssistantAction.Stop)
        assertNull(vm.state.value.pending)
        assertEquals("What is due?", vm.state.value.input)
        assertFalse(vm.state.value.asking)
    }
}
