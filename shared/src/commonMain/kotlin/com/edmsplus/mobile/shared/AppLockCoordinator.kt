package com.edmsplus.mobile.shared

import com.edmsplus.mobile.core.domain.profile.AppPreferences
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.navigation.AppLockController
import com.edmsplus.mobile.core.platform.LockTimeout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Decides when the app lock (spec A5) covers the signed-in content.
 *
 * - Cold start: locked when the lock switch is on and a saved sign-in was restored.
 * - Returning from the background after [LockTimeout]'s period (five minutes): locked.
 * - Signing in, switching workspace, or switching the lock off never locks.
 * - A new sign-in after the session ended opens unlocked; turning the switch off clears the lock.
 *
 * The lock screen (feature:auth) ends it through [AppLockController.unlock].
 */
internal class AppLockCoordinator(
    scope: CoroutineScope,
    private val preferences: StateFlow<AppPreferences>,
    private val session: StateFlow<Session>,
    foreground: StateFlow<Boolean>,
    private val timeout: LockTimeout,
) : AppLockController {
    // Computed before the first frame so locked content is never drawn.
    private val locked = MutableStateFlow(lockApplies())
    override val isLocked: StateFlow<Boolean> = locked.asStateFlow()

    init {
        scope.launch {
            foreground.collect { visible ->
                if (!visible) {
                    timeout.onBackgrounded()
                } else if (timeout.onForegrounded() && lockApplies()) {
                    locked.value = true
                }
            }
        }
        scope.launch {
            preferences.collect { if (!it.biometricLock) locked.value = false }
        }
        scope.launch {
            // A sign-in is proof of identity, so a session that starts fresh opens unlocked. Ending a
            // session does not clear the lock: the sign-out screen replaces the content on its own, and
            // clearing early could show the old content for a frame.
            var wasActive = session.value is Session.Active
            session.collect { current ->
                val active = current is Session.Active
                if (active && !wasActive) locked.value = false
                wasActive = active
            }
        }
    }

    override fun unlock() {
        locked.value = false
    }

    private fun lockApplies(): Boolean = preferences.value.biometricLock && session.value is Session.Active
}
