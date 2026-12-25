package com.edmsplus.mobile.feature.messages

import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.feature.messages.conversations.ConversationsAction
import com.edmsplus.mobile.feature.messages.conversations.ConversationsViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ConversationListsTest : MainDispatcherTest() {
    private val repo = FakeConversations(
        listOf(conversation(unread = 2), conversation(ConversationId("p"), title = "Procurement")),
    )

    private fun ConversationsViewModel.titles() = state.value.content.contentOrNull()?.map { it.title }

    @Test
    fun `search narrows the list and clearing it brings everything back`() = runTest {
        val vm = ConversationsViewModel(repo)
        advanceUntilIdle()
        vm.onAction(ConversationsAction.QueryChanged("proc"))
        advanceUntilIdle()
        assertEquals(listOf("Procurement"), vm.titles())
        vm.onAction(ConversationsAction.QueryChanged(""))
        advanceUntilIdle()
        assertEquals(2, vm.titles()?.size)
    }

    @Test
    fun `unread counts follow the repository`() = runTest {
        val vm = ConversationsViewModel(repo)
        advanceUntilIdle()
        assertEquals(2, vm.state.value.content.contentOrNull()?.first()?.unreadCount)
        repo.markRead(GROUP_ID)
        advanceUntilIdle()
        assertEquals(0, vm.state.value.content.contentOrNull()?.first()?.unreadCount)
    }
}
