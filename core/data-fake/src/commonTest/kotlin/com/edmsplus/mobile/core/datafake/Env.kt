package com.edmsplus.mobile.core.datafake

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.repo.FakeAssistantRepository
import com.edmsplus.mobile.core.datafake.repo.FakeBadgeRepository
import com.edmsplus.mobile.core.datafake.repo.FakeCalendarRepository
import com.edmsplus.mobile.core.datafake.repo.FakeCircularRepository
import com.edmsplus.mobile.core.datafake.repo.FakeConversationRepository
import com.edmsplus.mobile.core.datafake.repo.FakeDelegationRepository
import com.edmsplus.mobile.core.datafake.repo.FakeDemoController
import com.edmsplus.mobile.core.datafake.repo.FakeDirectoryRepository
import com.edmsplus.mobile.core.datafake.repo.FakeDocumentsRepository
import com.edmsplus.mobile.core.datafake.repo.FakeHomeRepository
import com.edmsplus.mobile.core.datafake.repo.FakeLetterRepository
import com.edmsplus.mobile.core.datafake.repo.FakeMeetingRepository
import com.edmsplus.mobile.core.datafake.repo.FakeMemoRepository
import com.edmsplus.mobile.core.datafake.repo.FakeNotificationRepository
import com.edmsplus.mobile.core.datafake.repo.FakePreferencesRepository
import com.edmsplus.mobile.core.datafake.repo.FakeProfileRepository
import com.edmsplus.mobile.core.datafake.repo.FakeRecycleBinRepository
import com.edmsplus.mobile.core.datafake.repo.FakeSearchRepository
import com.edmsplus.mobile.core.datafake.repo.FakeSessionRepository
import com.edmsplus.mobile.core.datafake.repo.FakeSignatureRepository
import com.edmsplus.mobile.core.datafake.repo.FakeTaskRepository
import com.edmsplus.mobile.core.datafake.repo.FakeTeamRepository
import com.edmsplus.mobile.core.datafake.repo.FakeWebSignInRepository
import com.edmsplus.mobile.core.datafake.repo.FakeWorkflowRepository
import com.edmsplus.mobile.core.datafake.repo.FakeWorkspaceRepository
import com.edmsplus.mobile.core.datafake.seed.Seed
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.session.Session
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.datetime.TimeZone

/** A clock that follows the test's virtual time, so `delay` and `now()` agree. */
internal class TestClock(private val scheduler: TestCoroutineScheduler, private val start: Instant) : Clock {
    override fun now(): Instant = start + scheduler.currentTime.milliseconds
}

/** All fake repositories on one store with no latency, signed in to a workspace. */
internal class Env(testScope: TestScope, scope: CoroutineScope, workspace: WorkspaceId? = Seed.NORTHWIND, latency: Latency = Latency.None) {
    val clock = TestClock(testScope.testScheduler, NOW)
    val store = FakeStore(clock, scope, FakeConfig(latency, TimeZone.UTC, chatReplyDelay = Duration.ZERO))
    val demo = FakeDemoController(store, kotlin.random.Random(7))
    val session = FakeSessionRepository(store)
    val workspaces = FakeWorkspaceRepository(store)
    val directory = FakeDirectoryRepository(store)
    val documents = FakeDocumentsRepository(store)
    val search = FakeSearchRepository(store)
    val workflows = FakeWorkflowRepository(store)
    val memos = FakeMemoRepository(store)
    val letters = FakeLetterRepository(store)
    val circulars = FakeCircularRepository(store)
    val tasks = FakeTaskRepository(store)
    val notifications = FakeNotificationRepository(store)
    val home = FakeHomeRepository(store)
    val badges = FakeBadgeRepository(store)
    val profile = FakeProfileRepository(store)
    val signature = FakeSignatureRepository(store)
    val preferences = FakePreferencesRepository(store)
    val webSignIn = FakeWebSignInRepository(store)
    val conversations = FakeConversationRepository(store)
    val calendar = FakeCalendarRepository(store)
    val meetings = FakeMeetingRepository(store)
    val teams = FakeTeamRepository(store)
    val delegations = FakeDelegationRepository(store)
    val recycleBin = FakeRecycleBinRepository(store)
    val assistant = FakeAssistantRepository(store)

    init {
        if (workspace != null) enter(workspace)
    }

    fun enter(id: WorkspaceId) = store.update { w ->
        val workspace = w.workspaces.first { it.id == id }
        w.copy(session = Session.Active(Seed.me(w, id), workspace))
    }

    companion object {
        /** A Wednesday, 10:00 UTC. */
        val NOW: Instant = Instant.parse("2026-12-23T10:00:00Z")
    }
}

/** The next `Content` value, skipping `Loading`. Fails the test on `Failed`. */
internal suspend fun <T> Flow<LoadState<T>>.content(): T {
    val state = first { it !is LoadState.Loading }
    assertIs<LoadState.Content<T>>(state, "expected content but was $state")
    return state.value
}

internal suspend fun <T> Flow<LoadState<T>>.state(): LoadState<T> = first { it !is LoadState.Loading }

internal fun <T> DataResult<T>.value(): T {
    assertIs<DataResult.Success<T>>(this, "expected success but was $this")
    return value
}

internal fun DataResult<*>.error() = (this as? DataResult.Failure)?.error
