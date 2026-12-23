package com.edmsplus.mobile.feature.settings

import app.cash.turbine.test
import com.edmsplus.mobile.core.platform.BiometricAvailability
import com.edmsplus.mobile.core.platform.BiometricResult
import com.edmsplus.mobile.feature.settings.applock.AppLockAction
import com.edmsplus.mobile.feature.settings.applock.AppLockEffect
import com.edmsplus.mobile.feature.settings.applock.AppLockRules
import com.edmsplus.mobile.feature.settings.applock.AppLockViewModel
import com.edmsplus.mobile.feature.settings.applock.LockBlocked
import com.edmsplus.mobile.feature.settings.applock.LockOutcome
import com.edmsplus.mobile.feature.settings.applock.LockStep
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

class AppLockRulesTest {
    @Test
    fun anAvailablePhoneChecksBeforeEitherChange() {
        assertEquals(LockStep.Authenticate, AppLockRules.firstStep(BiometricAvailability.Available, true))
        assertEquals(LockStep.Authenticate, AppLockRules.firstStep(BiometricAvailability.Available, false))
    }

    @Test
    fun aPhoneWithNothingToCheckExplainsInsteadOfTurningOn() {
        assertEquals(LockStep.Explain(LockBlocked.NoScreenLock), AppLockRules.firstStep(BiometricAvailability.NoHardware, true))
        assertEquals(LockStep.Explain(LockBlocked.NotEnrolled), AppLockRules.firstStep(BiometricAvailability.NotEnrolled, true))
    }

    @Test
    fun theLockCanStillBeTurnedOffWhenThePhoneCannotCheck() {
        assertEquals(LockStep.Apply, AppLockRules.firstStep(BiometricAvailability.NoHardware, false))
    }

    @Test
    fun everyBiometricResultMapsToAnOutcome() {
        assertEquals(LockOutcome.Changed, AppLockRules.outcome(BiometricResult.Success))
        assertEquals(LockOutcome.Dismissed, AppLockRules.outcome(BiometricResult.Cancelled))
        assertEquals(LockOutcome.TooManyAttempts, AppLockRules.outcome(BiometricResult.LockedOut))
        assertEquals(LockOutcome.Failed, AppLockRules.outcome(BiometricResult.Failed("x")))
        assertEquals(
            LockOutcome.Blocked(LockBlocked.NotEnrolled),
            AppLockRules.outcome(BiometricResult.Unavailable(BiometricAvailability.NotEnrolled)),
        )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppLockViewModelTest {
    private val preferences = FakePreferences()
    private val biometrics = FakeBiometrics()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = AppLockViewModel(preferences, biometrics)

    private fun toggle(turnOn: Boolean) = AppLockAction.Toggle(turnOn, "title", null)

    @Test
    fun successfulCheckTurnsTheLockOn() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(toggle(true))
            assertEquals(AppLockEffect.Result(true), awaitItem())
        }
        assertTrue(preferences.appPreferences.value.biometricLock)
        assertTrue(vm.state.value.enabled)
    }

    @Test
    fun successfulCheckTurnsTheLockOff() = runTest {
        preferences.setBiometricLock(true)
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(toggle(false))
            assertEquals(AppLockEffect.Result(false), awaitItem())
        }
        assertFalse(preferences.appPreferences.value.biometricLock)
        assertEquals(1, biometrics.prompts)
    }

    @Test
    fun cancellingTheCheckChangesNothingAndSaysNothing() = runTest {
        biometrics.result = BiometricResult.Cancelled
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(toggle(true))
            expectNoEvents()
        }
        assertFalse(preferences.appPreferences.value.biometricLock)
        assertFalse(vm.state.value.checking)
    }

    @Test
    fun lockedOutAndFailedChecksAreReportedWithoutChangingTheSetting() = runTest {
        val vm = viewModel()
        vm.effects.test {
            biometrics.result = BiometricResult.LockedOut
            vm.onAction(toggle(true))
            assertEquals(AppLockEffect.TooManyAttempts, awaitItem())
            biometrics.result = BiometricResult.Failed(null)
            vm.onAction(toggle(true))
            assertEquals(AppLockEffect.CheckFailed, awaitItem())
        }
        assertFalse(preferences.appPreferences.value.biometricLock)
    }

    @Test
    fun aPhoneWithoutAScreenLockExplainsAndNeverPrompts() {
        biometrics.availability = BiometricAvailability.NoHardware
        val vm = viewModel()
        assertEquals(LockBlocked.NoScreenLock, vm.state.value.blocked)
        vm.onAction(toggle(true))
        assertFalse(preferences.appPreferences.value.biometricLock)
        assertEquals(0, biometrics.prompts)
    }

    @Test
    fun theExplanationDisappearsOnceAScreenLockExists() {
        biometrics.availability = BiometricAvailability.NotEnrolled
        val vm = viewModel()
        assertEquals(LockBlocked.NotEnrolled, vm.state.value.blocked)
        biometrics.availability = BiometricAvailability.Available
        vm.onAction(AppLockAction.Refresh)
        assertNull(vm.state.value.blocked)
    }
}
