package com.edmsplus.mobile.feature.auth

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.navigation.CheckEmailReason
import com.edmsplus.mobile.feature.auth.checkemail.CheckEmailAction
import com.edmsplus.mobile.feature.auth.checkemail.CheckEmailEffect
import com.edmsplus.mobile.feature.auth.checkemail.CheckEmailUiState
import com.edmsplus.mobile.feature.auth.checkemail.CheckEmailViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

internal class CheckEmailViewModelTest : MainDispatcherTest() {
    private val session = FakeSessionRepository()
    private fun viewModel(reason: CheckEmailReason = CheckEmailReason.Registration) =
        CheckEmailViewModel("amara@example.com", reason, session)

    @Test
    fun resendStartsLockedForThirtySeconds() = runTest(dispatcher) {
        val vm = viewModel()
        advanceTimeBy(1)
        assertEquals(30, vm.state.value.resendSeconds)
        assertFalse(vm.state.value.canResend)
    }

    @Test
    fun countdownTicksDownAndUnlocksResend() = runTest(dispatcher) {
        val vm = viewModel()
        advanceTimeBy(10_001)
        assertEquals(20, vm.state.value.resendSeconds)
        advanceTimeBy(20_000)
        assertEquals(0, vm.state.value.resendSeconds)
        assertTrue(vm.state.value.canResend)
    }

    @Test
    fun resendBeforeTheCountdownEndsDoesNothing() = runTest(dispatcher) {
        val vm = viewModel()
        advanceTimeBy(5_000)
        vm.onAction(CheckEmailAction.Resend)
        advanceUntilIdle()
        assertEquals(0, session.resendCalls)
    }

    @Test
    fun resendAfterTheCountdownSendsAgainAndRestartsIt() = runTest(dispatcher) {
        val vm = viewModel()
        advanceTimeBy(30_001)
        vm.effects.test {
            vm.onAction(CheckEmailAction.Resend)
            advanceTimeBy(1)
            assertEquals(CheckEmailEffect.Resent, awaitItem())
        }
        assertEquals(1, session.resendCalls)
        assertEquals(CheckEmailUiState.RESEND_DELAY_SECONDS, vm.state.value.resendSeconds)
        assertFalse(vm.state.value.canResend)
    }

    @Test
    fun passwordResetResendsThroughTheResetRequest() = runTest(dispatcher) {
        val vm = viewModel(CheckEmailReason.PasswordReset)
        advanceTimeBy(30_001)
        vm.onAction(CheckEmailAction.Resend)
        advanceTimeBy(1)
        assertEquals(1, session.resetCalls)
        assertEquals(0, session.resendCalls)
    }

    @Test
    fun failedResendReportsItAndKeepsResendAvailable() = runTest(dispatcher) {
        session.resendResult = DataResult.Failure(DataError.Offline)
        val vm = viewModel()
        advanceTimeBy(30_001)
        vm.effects.test {
            vm.onAction(CheckEmailAction.Resend)
            advanceTimeBy(1)
            assertEquals(CheckEmailEffect.ResendFailed, awaitItem())
        }
        assertTrue(vm.state.value.canResend)
    }
}
