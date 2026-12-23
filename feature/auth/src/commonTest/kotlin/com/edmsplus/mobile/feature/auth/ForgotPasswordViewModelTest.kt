package com.edmsplus.mobile.feature.auth

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.feature.auth.forgot.ForgotPasswordAction
import com.edmsplus.mobile.feature.auth.forgot.ForgotPasswordEffect
import com.edmsplus.mobile.feature.auth.forgot.ForgotPasswordViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

internal class ForgotPasswordViewModelTest : MainDispatcherTest() {
    private val session = FakeSessionRepository()

    @Test
    fun invalidEmailIsRejectedBeforeAnyRequest() = runTest(dispatcher) {
        val vm = ForgotPasswordViewModel(session)
        vm.onAction(ForgotPasswordAction.EmailChanged("amara"))
        vm.onAction(ForgotPasswordAction.Submit)

        assertEquals(EmailError.Invalid, vm.state.value.emailError)
        assertEquals(0, session.resetCalls)
    }

    @Test
    fun validEmailOpensTheConfirmation() = runTest(dispatcher) {
        val vm = ForgotPasswordViewModel(session)
        vm.onAction(ForgotPasswordAction.EmailChanged("amara@example.com"))
        vm.effects.test {
            vm.onAction(ForgotPasswordAction.Submit)
            advanceUntilIdle()
            assertEquals(ForgotPasswordEffect.OpenCheckEmail("amara@example.com"), awaitItem())
        }
    }

    @Test
    fun failureKeepsTheFormAndShowsAProblem() = runTest(dispatcher) {
        session.resetResult = DataResult.Failure(DataError.Offline)
        val vm = ForgotPasswordViewModel(session)
        vm.onAction(ForgotPasswordAction.EmailChanged("amara@example.com"))
        vm.onAction(ForgotPasswordAction.Submit)
        advanceUntilIdle()

        assertTrue(vm.state.value.failed)
        assertEquals("amara@example.com", vm.state.value.email)
    }
}
