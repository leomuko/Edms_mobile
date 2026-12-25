package com.edmsplus.mobile.feature.messages.chat

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.domain.MessageId
import com.edmsplus.mobile.core.domain.messages.MessageStatus
import com.edmsplus.mobile.feature.messages.ChatDrafts
import com.edmsplus.mobile.feature.messages.FakeConversations
import com.edmsplus.mobile.feature.messages.FixedClock
import com.edmsplus.mobile.feature.messages.GROUP_ID
import com.edmsplus.mobile.feature.messages.ME
import com.edmsplus.mobile.feature.messages.MainDispatcherTest
import com.edmsplus.mobile.feature.messages.conversation
import com.edmsplus.mobile.feature.messages.message
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone

class ChatViewModelTest : MainDispatcherTest() {
    private val drafts = ChatDrafts()

    private fun viewModel(repo: FakeConversations) =
        ChatViewModel(GROUP_ID, repo, drafts, FixedClock, TimeZone.UTC)

    private fun ChatViewModel.messages() = state.value.content.contentOrNull()!!.messages

    private fun ChatViewModel.type(text: String) {
        onAction(ChatAction.DraftChanged(text))
        onAction(ChatAction.Send)
    }

    @Test
    fun `a sent message shows as sending at once and the composer clears`() = runTest {
        val repo = FakeConversations()
        repo.sendGate = CompletableDeferred()
        val vm = viewModel(repo)
        vm.type("  On my way  ")
        assertEquals("", vm.state.value.draft)
        assertEquals(MessageStatus.SENDING, vm.messages().single().status)
        assertEquals("On my way", vm.messages().single().text)
        vm.onAction(ChatAction.Send)
        assertEquals(1, repo.sent.size)
        repo.sendGate!!.complete(Unit)
        assertEquals(MessageStatus.SENT, vm.messages().single().status)
    }

    @Test
    fun `a failed send stays in the chat and can be retried`() = runTest {
        val repo = FakeConversations()
        val vm = viewModel(repo)
        repo.error = DataError.Offline
        vm.type("hello")
        val failed = vm.messages().single()
        assertEquals(MessageStatus.FAILED, failed.status)
        assertEquals("", vm.state.value.draft)
        repo.error = null
        vm.onAction(ChatAction.Retry(failed.id))
        assertEquals(listOf(failed.id), repo.retried)
        assertEquals(MessageStatus.SENT, vm.messages().single().status)
    }

    @Test
    fun `a rejected send hands the text back`() = runTest {
        val repo = FakeConversations()
        repo.error = DataError.Validation(mapOf("text" to "Too long"))
        val vm = viewModel(repo)
        vm.effects.test {
            vm.type("hello")
            assertEquals(ChatEffect.ScrollToLatest, awaitItem())
            assertEquals(ChatEffect.ShowError(repo.error!!), awaitItem())
        }
        assertEquals("hello", vm.state.value.draft)
    }

    @Test
    fun `typed text survives leaving the chat`() = runTest {
        val repo = FakeConversations()
        viewModel(repo).onAction(ChatAction.DraftChanged("half written"))
        assertEquals("half written", viewModel(repo).state.value.draft)
    }

    @Test
    fun `reply sends the quoted message id and ends reply mode`() = runTest {
        val repo = FakeConversations(messages = listOf(message("1")))
        val vm = viewModel(repo)
        vm.onAction(ChatAction.Reply(MessageId("1")))
        vm.type("Yes")
        assertEquals("Yes" to MessageId("1"), repo.sent.single())
        assertEquals(ComposerMode.New, vm.state.value.mode)
    }

    @Test
    fun `editing an own message saves it and restores the earlier draft`() = runTest {
        val repo = FakeConversations(messages = listOf(message("1", ME, "Frist")))
        val vm = viewModel(repo)
        vm.onAction(ChatAction.DraftChanged("unsent"))
        vm.onAction(ChatAction.Edit(MessageId("1")))
        assertEquals("Frist", vm.state.value.draft)
        vm.type("First")
        assertEquals(MessageId("1") to "First", repo.edits.single())
        assertEquals("unsent", vm.state.value.draft)
        assertTrue(repo.sent.isEmpty())
    }

    @Test
    fun `others' messages cannot be edited or deleted`() = runTest {
        val repo = FakeConversations(messages = listOf(message("1")))
        val vm = viewModel(repo)
        vm.onAction(ChatAction.Edit(MessageId("1")))
        assertEquals(ComposerMode.New, vm.state.value.mode)
        vm.onAction(ChatAction.RequestDelete(MessageId("1")))
        assertNull(vm.state.value.deleteMessage)
        vm.onAction(ChatAction.ConfirmDelete)
        assertTrue(repo.deletes.isEmpty())
    }

    @Test
    fun `message rules follow owner, status and deletion`() {
        val mine = message("1", ME)
        assertTrue(mine.canEdit && mine.canDelete && mine.canReply)
        val failed = message("2", ME, status = MessageStatus.FAILED)
        assertTrue(failed.canRetry && failed.canDelete)
        assertFalse(failed.canEdit || failed.canReply || failed.canReact)
        val sending = message("3", ME, status = MessageStatus.SENDING)
        assertFalse(sending.hasActions)
        val gone = message("4", ME, deleted = true)
        assertFalse(gone.hasActions)
        val theirs = message("5")
        assertTrue(theirs.canReply && theirs.canReact)
        assertFalse(theirs.canEdit || theirs.canDelete)
    }

    @Test
    fun `delete asks first and then deletes`() = runTest {
        val repo = FakeConversations(messages = listOf(message("1", ME)))
        val vm = viewModel(repo)
        vm.onAction(ChatAction.RequestDelete(MessageId("1")))
        assertEquals(MessageId("1"), vm.state.value.deleteMessage?.id)
        assertTrue(repo.deletes.isEmpty())
        vm.effects.test {
            vm.onAction(ChatAction.ConfirmDelete)
            assertEquals(ChatEffect.MessageDeleted, awaitItem())
        }
        assertEquals(listOf(MessageId("1")), repo.deletes)
    }

    @Test
    fun `reacting toggles through the repository and closes the sheet`() = runTest {
        val repo = FakeConversations(messages = listOf(message("1")))
        val vm = viewModel(repo)
        vm.onAction(ChatAction.OpenActions(MessageId("1")))
        vm.onAction(ChatAction.React(MessageId("1"), "\uD83D\uDC4D"))
        vm.onAction(ChatAction.React(MessageId("1"), "\uD83D\uDC4D"))
        assertEquals(2, repo.reactions.size)
        assertNull(vm.state.value.actionsFor)
    }

    @Test
    fun `opening an unread chat marks it read`() = runTest {
        val repo = FakeConversations(listOf(conversation(unread = 2)), listOf(message("1")))
        viewModel(repo)
        assertEquals(listOf(GROUP_ID), repo.markedRead)
        assertEquals(0, repo.conversationState.value.single().unreadCount)
    }

    @Test
    fun `messages arriving while reading further up are counted until the user returns`() = runTest {
        val repo = FakeConversations(messages = listOf(message("1")))
        val vm = viewModel(repo)
        vm.onAction(ChatAction.AtBottomChanged(false))
        repo.conversationState.update { listOf(conversation(unread = 1)) }
        repo.messageState.update { it + message("2") }
        assertEquals(1, vm.state.value.unseenCount)
        assertTrue(repo.markedRead.isEmpty())
        vm.onAction(ChatAction.AtBottomChanged(true))
        assertEquals(0, vm.state.value.unseenCount)
        assertEquals(listOf(GROUP_ID), repo.markedRead)
    }

    @Test
    fun `nothing is read while another screen covers the chat`() = runTest {
        val repo = FakeConversations(messages = listOf(message("1")))
        val vm = viewModel(repo)
        vm.onAction(ChatAction.OnScreenChanged(false))
        repo.conversationState.update { listOf(conversation(unread = 1)) }
        repo.messageState.update { it + message("2") }
        assertTrue(repo.markedRead.isEmpty())
        vm.onAction(ChatAction.OnScreenChanged(true))
        assertEquals(listOf(GROUP_ID), repo.markedRead)
    }

    @Test
    fun `a conversation that is gone shows the failure`() = runTest {
        val repo = FakeConversations(items = emptyList())
        val vm = viewModel(repo)
        assertNull(vm.state.value.content.contentOrNull())
        assertFalse(vm.state.value.canSend)
    }
}
