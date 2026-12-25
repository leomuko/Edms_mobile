package com.edmsplus.mobile.feature.messages

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.feature.messages.newchat.GroupError
import com.edmsplus.mobile.feature.messages.newchat.NewChatEffect
import com.edmsplus.mobile.feature.messages.newchat.NewGroupAction
import com.edmsplus.mobile.feature.messages.newchat.NewGroupViewModel
import com.edmsplus.mobile.feature.messages.newchat.NewMessageAction
import com.edmsplus.mobile.feature.messages.newchat.NewMessageViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class NewChatViewModelTest : MainDispatcherTest() {
    private val repo = FakeConversations()

    private fun group() = NewGroupViewModel(repo, FakeDirectory(), FakeSession())

    @Test
    fun `people never include the signed-in user`() = runTest {
        val vm = NewMessageViewModel(repo, FakeDirectory(), FakeSession())
        advanceUntilIdle()
        assertEquals(listOf(PRIYA, SAM), vm.state.value.people.contentOrNull())
    }

    @Test
    fun `picking a person opens the direct chat`() = runTest {
        val vm = NewMessageViewModel(repo, FakeDirectory(), FakeSession())
        vm.effects.test {
            vm.onAction(NewMessageAction.Pick(PRIYA.userNo))
            assertEquals(NewChatEffect.OpenChat(ConversationId("direct-2")), awaitItem())
        }
    }

    @Test
    fun `a failure to open lets the user try again`() = runTest {
        repo.error = DataError.Offline
        val vm = NewMessageViewModel(repo, FakeDirectory(), FakeSession())
        vm.effects.test {
            vm.onAction(NewMessageAction.Pick(PRIYA.userNo))
            assertEquals(NewChatEffect.ShowError(DataError.Offline), awaitItem())
        }
        assertNull(vm.state.value.opening)
    }

    @Test
    fun `a group needs a name and a member, and errors clear as they are fixed`() = runTest {
        val vm = group()
        assertNull(vm.state.value.nameError)
        vm.onAction(NewGroupAction.Create)
        assertEquals(GroupError.NameRequired, vm.state.value.nameError)
        assertEquals(GroupError.MembersRequired, vm.state.value.membersError)
        assertTrue(repo.groups.isEmpty())
        vm.onAction(NewGroupAction.NameChanged("Office move"))
        vm.onAction(NewGroupAction.Toggle(SAM.userNo))
        assertNull(vm.state.value.nameError)
        assertNull(vm.state.value.membersError)
    }

    @Test
    fun `a valid group is created once`() = runTest {
        val vm = group()
        vm.onAction(NewGroupAction.NameChanged(" Office move "))
        vm.onAction(NewGroupAction.Toggle(SAM.userNo))
        vm.effects.test {
            vm.onAction(NewGroupAction.Create)
            vm.onAction(NewGroupAction.Create)
            assertEquals(NewChatEffect.OpenChat(ConversationId("new")), awaitItem())
        }
        assertEquals(listOf("Office move" to listOf(SAM.userNo)), repo.groups)
    }

    @Test
    fun `selection is kept while searching`() = runTest {
        val vm = group()
        vm.onAction(NewGroupAction.Toggle(SAM.userNo))
        vm.onAction(NewGroupAction.QueryChanged("priya"))
        advanceUntilIdle()
        assertEquals(setOf(SAM.userNo), vm.state.value.selected)
        assertEquals(listOf(PRIYA), vm.state.value.people.contentOrNull())
    }
}
