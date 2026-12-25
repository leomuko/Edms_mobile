package com.edmsplus.mobile.feature.auth

import com.edmsplus.mobile.core.navigation.AppLockController
import com.edmsplus.mobile.core.platform.BiometricAuthenticator
import com.edmsplus.mobile.core.platform.BiometricAvailability
import com.edmsplus.mobile.core.platform.BiometricResult
import com.edmsplus.mobile.feature.auth.lock.AppLockAction
import com.edmsplus.mobile.feature.auth.lock.AppLockViewModel
import com.edmsplus.mobile.feature.auth.lock.LockProblem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

private class FakeAuthenticator(var result: BiometricResult = BiometricResult.Success) : BiometricAuthenticator {
    var prompts = 0
    override fun availability() = BiometricAvailability.Available

    override suspend fun authenticate(title: String, subtitle: String?): BiometricResult {
        prompts++
        return result
    }
}

private class FakeLock : AppLockController {
    private val locked = MutableStateFlow(true)
    override val isLocked: StateFlow<Boolean> = locked
    override fun unlock() {
        locked.value = false
    }
}

internal class AppLockViewModelTest : MainDispatcherTest() {
    private val authenticator = FakeAuthenticator()
    private val lock = FakeLock()
    private val session = FakeSessionRepository()

    private fun viewModel() = AppLockViewModel("Unlock", authenticator, lock, session)

    @Test
    fun promptsAsSoonAsTheScreenAppearsAndUnlocksOnSuccess() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(1, authenticator.prompts)
        assertFalse(lock.isLocked.value)
        assertNull(vm.state.value.problem)
    }

    @Test
    fun cancellingKeepsTheLockWithoutAnErrorSoUnlockCanRetry() = runTest(dispatcher) {
        authenticator.result = BiometricResult.Cancelled
        val vm = viewModel()
        advanceUntilIdle()
        assertTrue(lock.isLocked.value)
        assertNull(vm.state.value.problem)

        authenticator.result = BiometricResult.Success
        vm.onAction(AppLockAction.Unlock)
        advanceUntilIdle()
        assertFalse(lock.isLocked.value)
        assertEquals(2, authenticator.prompts)
    }

    @Test
    fun failureAndLockoutAndMissingBiometricsShowTheirOwnProblem() = runTest(dispatcher) {
        authenticator.result = BiometricResult.Failed("no match")
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(LockProblem.Failed, vm.state.value.problem)

        authenticator.result = BiometricResult.LockedOut
        vm.onAction(AppLockAction.Unlock)
        advanceUntilIdle()
        assertEquals(LockProblem.LockedOut, vm.state.value.problem)

        authenticator.result = BiometricResult.Unavailable(BiometricAvailability.NotEnrolled)
        vm.onAction(AppLockAction.Unlock)
        advanceUntilIdle()
        assertEquals(LockProblem.Unavailable, vm.state.value.problem)
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun signingInWithPasswordSignsOutAndLeavesTheLockToTheShell() = runTest(dispatcher) {
        authenticator.result = BiometricResult.Cancelled
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(AppLockAction.SignInWithPassword)
        advanceUntilIdle()

        assertEquals(1, session.signOutCalls)
        assertTrue(lock.isLocked.value)
    }
}
