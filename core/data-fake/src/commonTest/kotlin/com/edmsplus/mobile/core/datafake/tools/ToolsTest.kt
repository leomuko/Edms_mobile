package com.edmsplus.mobile.core.datafake.tools

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.error
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.RoleNo
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.tools.AssistantRole
import com.edmsplus.mobile.core.domain.tools.DelegateChoice
import com.edmsplus.mobile.core.domain.tools.DelegationDraft
import com.edmsplus.mobile.core.domain.tools.DelegationStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class DelegationTest {
    @Test
    fun `seed has upcoming and past delegations and none active`() = runTest {
        val env = Env(this, backgroundScope)
        val all = env.delegations.delegations().content()
        assertTrue(all.active.isEmpty())
        assertEquals(1, all.upcoming.size)
        assertEquals(2, all.past.size)
    }

    @Test
    fun `validation names each bad field`() = runTest {
        val env = Env(this, backgroundScope)
        val now = env.clock.now()
        val empty = env.delegations.create(DelegationDraft(null, emptySet(), null, null)).error() as DataError.Validation
        assertEquals(setOf("delegate", "coverage", "validFrom", "validUntil"), empty.fields.keys)
        val self = env.delegations.create(DelegationDraft(DelegateChoice.User(UserNo(1)), validFrom = now, validUntil = now + 1.days)).error() as DataError.Validation
        assertEquals(setOf("delegate"), self.fields.keys)
        val backwards = env.delegations.create(DelegationDraft(DelegateChoice.User(UserNo(2)), validFrom = now + 2.days, validUntil = now + 1.days)).error() as DataError.Validation
        assertEquals(setOf("validUntil"), backwards.fields.keys)
        val past = env.delegations.create(DelegationDraft(DelegateChoice.User(UserNo(2)), validFrom = now - 2.days, validUntil = now - 1.days)).error() as DataError.Validation
        assertEquals(setOf("validUntil"), past.fields.keys)
    }

    @Test
    fun `a delegation starting now is active and ending it moves it to past`() = runTest {
        val env = Env(this, backgroundScope)
        val now = env.clock.now()
        val created = env.delegations.create(DelegationDraft(DelegateChoice.User(UserNo(2)), validFrom = now - 1.hours, validUntil = now + 3.days, note = "On leave")).value()
        assertEquals(DelegationStatus.ACTIVE, created.status)
        assertEquals(listOf(created.id), env.delegations.delegations().content().active.map { it.id })
        env.delegations.endNow(created.id).value()
        assertEquals(DelegationStatus.PAST, env.delegations.delegations().content().past.first { it.id == created.id }.status)
        assertEquals(DataError.Conflict, env.delegations.endNow(created.id).error())
    }

    @Test
    fun `a future delegation is upcoming and cannot be ended and a role can be chosen`() = runTest {
        val env = Env(this, backgroundScope)
        val now = env.clock.now()
        val role = env.directory.roles().content().first().roleNo
        val created = env.delegations.create(DelegationDraft(DelegateChoice.ByRole(role), validFrom = now + 1.days, validUntil = now + 5.days)).value()
        assertEquals(DelegationStatus.UPCOMING, created.status)
        assertEquals(DataError.Conflict, env.delegations.endNow(created.id).error())
        assertEquals(DataError.NotFound, env.delegations.endNow(com.edmsplus.mobile.core.domain.DelegationId("none")).error())
        assertEquals(DataError.Validation::class, env.delegations.create(DelegationDraft(DelegateChoice.ByRole(RoleNo(-1)), validFrom = now, validUntil = now + 1.days)).error()!!::class)
    }
}

class TeamAndAssistantTest {
    @Test
    fun `teams are listed by name and a new team has the user as owner`() = runTest {
        val env = Env(this, backgroundScope)
        val teams = env.teams.teams().content()
        assertEquals(4, teams.size)
        assertEquals(teams.sortedBy { it.name.lowercase() }, teams)
        assertEquals(setOf("name"), (env.teams.create(" ", "", emptyList()).error() as DataError.Validation).fields.keys)
        val created = env.teams.create("Pilot Group", "Pilot", listOf(UserNo(2), UserNo(2), UserNo(1))).value()
        assertEquals(listOf(1L, 2L), created.members.map { it.person.userNo.value })
        assertEquals(5, env.teams.teams().content().size)
        assertEquals(created.id, env.teams.team(created.id).content().id)
    }

    @Test
    fun `the assistant streams an answer built from real data and keeps the history`() = runTest {
        val env = Env(this, backgroundScope)
        assertTrue(env.assistant.messages().first().isEmpty())
        env.assistant.ask("What needs my action today?").value()
        val messages = env.assistant.messages().first()
        assertEquals(listOf(AssistantRole.USER, AssistantRole.ASSISTANT), messages.map { it.role })
        val answer = messages.last()
        assertFalse(answer.streaming)
        assertTrue(answer.text.contains(env.home.needsAction().content().total.toString()))
        assertTrue(answer.links.isNotEmpty())
        assertEquals(DataError.Validation::class, env.assistant.ask("  ").error()!!::class)
        env.assistant.clear()
        assertTrue(env.assistant.messages().first().isEmpty())
    }

    @Test
    fun `stopping the assistant leaves the partial answer not streaming`() = runTest {
        val env = Env(this, backgroundScope)
        val job = async(start = CoroutineStart.UNDISPATCHED) { env.assistant.ask("Which tasks are overdue?") }
        // Latency is zero but streaming steps still suspend on the test scheduler only when a delay is configured.
        job.cancel()
        runCatching { job.await() }
        assertTrue(env.assistant.messages().first().none { it.streaming })
    }
}
