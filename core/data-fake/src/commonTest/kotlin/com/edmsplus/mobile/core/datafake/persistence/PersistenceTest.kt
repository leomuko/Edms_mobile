package com.edmsplus.mobile.core.datafake.persistence

import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.FakeConfig
import com.edmsplus.mobile.core.datafake.Latency
import com.edmsplus.mobile.core.datafake.repo.FakePreferencesRepository
import com.edmsplus.mobile.core.datafake.repo.FakeSessionRepository
import com.edmsplus.mobile.core.datafake.seed.Seed
import com.edmsplus.mobile.core.datafake.store.DemoPersistence
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.domain.documents.SortBy
import com.edmsplus.mobile.core.domain.documents.SortDirection
import com.edmsplus.mobile.core.domain.profile.AppTheme
import com.edmsplus.mobile.core.domain.profile.DocumentsLayout
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.platform.InMemoryKeyValueStore
import com.edmsplus.mobile.core.platform.KeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone

/** "Process death": a new store over the same key-value store. */
class PersistenceTest {
    private fun TestScope.launchApp(kv: KeyValueStore, scope: CoroutineScope): FakeStore {
        val clock = com.edmsplus.mobile.core.datafake.TestClock(testScheduler, Env.NOW)
        return FakeStore(clock, scope, FakeConfig(Latency.None, TimeZone.UTC, chatReplyDelay = Duration.ZERO), DemoPersistence(kv))
    }

    @Test
    fun `signing in with keep me signed in restores the workspace after a restart`() = runTest {
        val kv = InMemoryKeyValueStore()
        val first = launchApp(kv, backgroundScope)
        val session = FakeSessionRepository(first)
        session.signIn("amara.okello@example.com", "secret1", keepSignedIn = true)
        session.selectWorkspace(Seed.LAKESIDE)
        runCurrent()

        val restarted = launchApp(kv, backgroundScope)
        val restored = assertIs<Session.Active>(restarted.world.value.session)
        assertEquals(Seed.LAKESIDE, restored.workspace.id)
        assertEquals(true, restarted.keepSignedIn.value)
    }

    @Test
    fun `without keep me signed in nothing is restored`() = runTest {
        val kv = InMemoryKeyValueStore()
        val first = launchApp(kv, backgroundScope)
        val session = FakeSessionRepository(first)
        session.signIn("amara.okello@example.com", "secret1", keepSignedIn = false)
        session.selectWorkspace(Seed.NORTHWIND)
        runCurrent()

        assertEquals(Session.SignedOut, launchApp(kv, backgroundScope).world.value.session)
    }

    @Test
    fun `signing out forgets the saved sign-in`() = runTest {
        val kv = InMemoryKeyValueStore()
        val first = launchApp(kv, backgroundScope)
        val session = FakeSessionRepository(first)
        session.signIn("amara.okello@example.com", "secret1", keepSignedIn = true)
        session.selectWorkspace(Seed.NORTHWIND)
        runCurrent()
        session.signOut()
        runCurrent()

        assertNull(kv.get(DemoPersistence.KEY_WORKSPACE))
        assertEquals(Session.SignedOut, launchApp(kv, backgroundScope).world.value.session)
    }

    @Test
    fun `an unknown saved workspace is ignored`() = runTest {
        val kv = InMemoryKeyValueStore()
        kv.put(DemoPersistence.KEY_WORKSPACE, "99999")
        assertEquals(Session.SignedOut, launchApp(kv, backgroundScope).world.value.session)
    }

    @Test
    fun `theme lock and documents view survive a restart and a demo reset`() = runTest {
        val kv = InMemoryKeyValueStore()
        val first = launchApp(kv, backgroundScope)
        val prefs = FakePreferencesRepository(first)
        prefs.setTheme(AppTheme.DARK)
        prefs.setBiometricLock(true)
        prefs.setDocumentsLayout(DocumentsLayout.GRID)
        prefs.setDocumentsSort(SortBy.SIZE, SortDirection.DESCENDING)
        runCurrent()
        first.reset()

        val restored = launchApp(kv, backgroundScope).world.value.appPreferences
        assertEquals(AppTheme.DARK, restored.theme)
        assertEquals(true, restored.biometricLock)
        assertEquals(DocumentsLayout.GRID, restored.documentsLayout)
        assertEquals(SortBy.SIZE, restored.documentsSortBy)
        assertEquals(SortDirection.DESCENDING, restored.documentsSortDirection)
        assertEquals(AppTheme.DARK, first.world.value.appPreferences.theme)
    }

    @Test
    fun `without a store the data still works and starts signed out`() = runTest {
        val env = Env(this, backgroundScope, workspace = null)
        assertEquals(Session.SignedOut, env.session.session.value)
        assertEquals(AppTheme.SYSTEM, env.preferences.appPreferences.value.theme)
    }
}
