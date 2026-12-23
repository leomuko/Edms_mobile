package com.edmsplus.mobile.shared

import com.edmsplus.mobile.core.domain.profile.AppPreferences
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.platform.LockTimeout
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class AppLockCoordinatorTest {
    private var now = Instant.fromEpochSeconds(1_700_000_000)
    private val preferences = MutableStateFlow(AppPreferences(biometricLock = true))
    private val session = MutableStateFlow<Session>(activeIn(104))
    private val foreground = MutableStateFlow(true)

    // Unconfined so the collectors react at once, like Main.immediate in the app.
    private fun TestScope.started() = AppLockCoordinator(
        scope = kotlinx.coroutines.CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        preferences = preferences,
        session = session,
        foreground = foreground,
        timeout = LockTimeout(5.minutes) { now },
    )

    @Test
    fun `cold start with the lock on and a restored sign-in is locked`() = runTest {
        assertTrue(started().isLocked.value)
    }

    @Test
    fun `cold start with the lock off is open`() = runTest {
        preferences.value = AppPreferences(biometricLock = false)
        assertFalse(started().isLocked.value)
    }

    @Test
    fun `cold start signed out is open, and signing in does not lock`() = runTest {
        session.value = Session.SignedOut
        val lock = started()
        assertFalse(lock.isLocked.value)
        session.value = activeIn(104)
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun `unlock opens it`() = runTest {
        val lock = started()
        lock.unlock()
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun `short trips to the background do not lock`() = runTest {
        val lock = started().also { it.unlock() }
        foreground.value = false
        now += 4.minutes + 59.seconds
        foreground.value = true
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun `five minutes in the background locks`() = runTest {
        val lock = started().also { it.unlock() }
        foreground.value = false
        now += 5.minutes
        foreground.value = true
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun `a clock moved back locks`() = runTest {
        val lock = started().also { it.unlock() }
        foreground.value = false
        now -= 1.minutes
        foreground.value = true
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun `a long absence does not lock when the switch is off`() = runTest {
        preferences.value = AppPreferences(biometricLock = false)
        val lock = started()
        foreground.value = false
        now += 30.minutes
        foreground.value = true
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun `staying locked while backgrounded for a short time`() = runTest {
        val lock = started()
        foreground.value = false
        now += 10.seconds
        foreground.value = true
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun `turning the switch off clears the lock`() = runTest {
        val lock = started()
        preferences.value = AppPreferences(biometricLock = false)
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun `sign out while locked keeps the lock until a new sign-in, which opens unlocked`() = runTest {
        val lock = started()
        assertTrue(lock.isLocked.value)
        session.value = Session.SignedOut
        assertTrue(lock.isLocked.value)
        session.value = Session.NeedsWorkspace(testUser)
        assertTrue(lock.isLocked.value)
        session.value = activeIn(104)
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun `a signed-out app does not lock on return, and the next sign-in is not locked`() = runTest {
        val lock = started().also { it.unlock() }
        session.value = Session.SignedOut
        foreground.value = false
        now += 10.minutes
        foreground.value = true
        assertFalse(lock.isLocked.value)
        session.value = activeIn(104)
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun `switching workspace does not lock`() = runTest {
        val lock = started().also { it.unlock() }
        session.value = activeIn(212)
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun `restored session on cold start is locked`() = runTest {
        session.value = activeIn(212)
        assertTrue(started().isLocked.value)
    }
}
