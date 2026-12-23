package com.edmsplus.mobile.feature.auth

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.feature.auth.register.ConfirmError
import com.edmsplus.mobile.feature.auth.register.RegisterAction
import com.edmsplus.mobile.feature.auth.register.RegisterEffect
import com.edmsplus.mobile.feature.auth.register.RegisterViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

internal class RegisterViewModelTest : MainDispatcherTest() {
    private val session = FakeSessionRepository()
    private fun viewModel() = RegisterViewModel(session)

    private fun RegisterViewModel.fill(
        name: String = "Amara Okello",
        email: String = "amara@example.com",
        password: String = "abcdef12",
        confirm: String = password,
    ) {
        onAction(RegisterAction.NameChanged(name))
        onAction(RegisterAction.EmailChanged(email))
        onAction(RegisterAction.PasswordChanged(password))
        onAction(RegisterAction.ConfirmChanged(confirm))
    }

    @Test
    fun passwordRulesUpdateLiveWhileTyping() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(RegisterAction.PasswordChanged("abc"))
        assertFalse(vm.state.value.rules.longEnough)
        assertFalse(vm.state.value.rules.hasNumber)
        assertTrue(vm.state.value.rules.hasLetter)

        vm.onAction(RegisterAction.PasswordChanged("abcdef12"))
        assertTrue(vm.state.value.rules.satisfied)
    }

    @Test
    fun emptyFormShowsEveryError() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(RegisterAction.Submit)

        with(vm.state.value) {
            assertTrue(nameRequired)
            assertEquals(EmailError.Required, emailError)
            assertTrue(passwordRulesFailed)
            assertEquals(ConfirmError.Required, confirmError)
        }
        assertTrue(session.registrations.isEmpty())
    }

    @Test
    fun weakPasswordBlocksSubmit() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fill(password = "short1")
        vm.onAction(RegisterAction.Submit)

        assertTrue(vm.state.value.passwordRulesFailed)
        assertTrue(session.registrations.isEmpty())
    }

    @Test
    fun mismatchedConfirmationIsReportedAndFixedLive() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fill(confirm = "different1")
        vm.onAction(RegisterAction.Submit)
        assertEquals(ConfirmError.Mismatch, vm.state.value.confirmError)

        vm.onAction(RegisterAction.ConfirmChanged("abcdef12"))
        assertEquals(null, vm.state.value.confirmError)
    }

    @Test
    fun validFormRegistersAndOpensCheckEmail() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fill(email = " amara@example.com ")
        vm.effects.test {
            vm.onAction(RegisterAction.Submit)
            advanceUntilIdle()
            assertEquals(RegisterEffect.OpenCheckEmail("amara@example.com"), awaitItem())
        }
        assertEquals(listOf(Triple("Amara Okello", "amara@example.com", "abcdef12")), session.registrations)
        assertFalse(vm.state.value.submitting)
    }

    @Test
    fun serverValidationErrorsLandOnTheirFields() = runTest(dispatcher) {
        session.registerResult = DataResult.Failure(DataError.Validation(mapOf("email" to "taken")))
        val vm = viewModel()
        vm.fill()
        vm.onAction(RegisterAction.Submit)
        advanceUntilIdle()

        assertEquals(EmailError.Invalid, vm.state.value.emailError)
        assertFalse(vm.state.value.submitting)
    }

    @Test
    fun unexpectedFailureShowsGenericProblem() = runTest(dispatcher) {
        session.registerResult = DataResult.Failure(DataError.Offline)
        val vm = viewModel()
        vm.fill()
        vm.onAction(RegisterAction.Submit)
        advanceUntilIdle()

        assertTrue(vm.state.value.failed)
    }
}
