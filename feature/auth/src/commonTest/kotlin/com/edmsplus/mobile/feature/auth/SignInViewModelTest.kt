package com.edmsplus.mobile.feature.auth

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.feature.auth.signin.SignInAction
import com.edmsplus.mobile.feature.auth.signin.SignInBusy
import com.edmsplus.mobile.feature.auth.signin.SignInEffect
import com.edmsplus.mobile.feature.auth.signin.SignInProblem
import com.edmsplus.mobile.feature.auth.signin.SignInViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

internal class SignInViewModelTest : MainDispatcherTest() {
    private val session = FakeSessionRepository()
    private fun viewModel() = SignInViewModel(session)

    private fun SignInViewModel.fill(email: String, password: String) {
        onAction(SignInAction.EmailChanged(email))
        onAction(SignInAction.PasswordChanged(password))
    }

    @Test
    fun emptyFormShowsBothErrorsAndDoesNotCallTheRepository() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(SignInAction.SignIn)
        advanceUntilIdle()

        assertEquals(EmailError.Required, vm.state.value.emailError)
        assertTrue(vm.state.value.passwordRequired)
        assertTrue(session.signIns.isEmpty())
    }

    @Test
    fun malformedEmailIsRejectedAndClearsOnceFixed() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fill("amara@", "secret")
        vm.onAction(SignInAction.SignIn)
        assertEquals(EmailError.Invalid, vm.state.value.emailError)

        vm.onAction(SignInAction.EmailChanged("amara@example.com"))
        assertNull(vm.state.value.emailError)
    }

    @Test
    fun errorsAreNotShownBeforeTheFirstSubmit() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(SignInAction.EmailChanged("nope"))
        assertNull(vm.state.value.emailError)
    }

    @Test
    fun validFormSignsInWithTrimmedEmail() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fill("  amara@example.com ", "secret")
        vm.onAction(SignInAction.KeepSignedInChanged(false))
        vm.onAction(SignInAction.SignIn)
        advanceUntilIdle()

        assertEquals(listOf(Triple("amara@example.com", "secret", false)), session.signIns)
        assertEquals(SignInBusy.None, vm.state.value.busy)
        assertNull(vm.state.value.problem)
    }

    @Test
    fun wrongPasswordShowsBadCredentialsAboveTheForm() = runTest(dispatcher) {
        session.signInResult = DataResult.Failure(DataError.Unauthorized)
        val vm = viewModel()
        vm.fill("amara@example.com", "wrong")
        vm.onAction(SignInAction.SignIn)
        advanceUntilIdle()

        assertEquals(SignInProblem.BadCredentials, vm.state.value.problem)
        assertFalse(vm.state.value.isBusy)
    }

    @Test
    fun editingAFieldClearsTheSignInProblem() = runTest(dispatcher) {
        session.signInResult = DataResult.Failure(DataError.Unauthorized)
        val vm = viewModel()
        vm.fill("amara@example.com", "wrong")
        vm.onAction(SignInAction.SignIn)
        advanceUntilIdle()

        vm.onAction(SignInAction.PasswordChanged("better"))
        assertNull(vm.state.value.problem)
    }

    @Test
    fun offlineAndUnknownFailuresHaveTheirOwnMessage() = runTest(dispatcher) {
        session.signInResult = DataResult.Failure(DataError.Offline)
        val vm = viewModel()
        vm.fill("amara@example.com", "secret")
        vm.onAction(SignInAction.SignIn)
        advanceUntilIdle()
        assertEquals(SignInProblem.Offline, vm.state.value.problem)

        session.signInResult = DataResult.Failure(DataError.Unknown("boom"))
        vm.onAction(SignInAction.SignIn)
        advanceUntilIdle()
        assertEquals(SignInProblem.Generic, vm.state.value.problem)
    }

    @Test
    fun googleSignInRespectsKeepMeSignedIn() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(SignInAction.KeepSignedInChanged(false))
        vm.onAction(SignInAction.Google)
        advanceUntilIdle()
        assertEquals(false, session.googleKeepSignedIn)
    }

    @Test
    fun secondTapWhileRequestRunsIsIgnored() = runTest(dispatcher) {
        session.gate = CompletableDeferred()
        val vm = viewModel()
        vm.fill("amara@example.com", "secret")
        vm.onAction(SignInAction.SignIn)
        vm.onAction(SignInAction.SignIn)
        vm.onAction(SignInAction.Google)
        advanceUntilIdle()

        assertEquals(1, session.signIns.size)
        assertEquals(0, session.googleCalls)
        assertEquals(SignInBusy.Password, vm.state.value.busy)

        session.gate?.complete(Unit)
        advanceUntilIdle()
        assertEquals(SignInBusy.None, vm.state.value.busy)
    }

    @Test
    fun googleShowsProgressOnItsOwnButton() = runTest(dispatcher) {
        session.gate = CompletableDeferred()
        val vm = viewModel()
        vm.onAction(SignInAction.Google)
        advanceUntilIdle()
        assertEquals(SignInBusy.Google, vm.state.value.busy)

        session.gate?.complete(Unit)
        advanceUntilIdle()
        assertEquals(SignInBusy.None, vm.state.value.busy)
    }

    @Test
    fun linksEmitNavigationEffects() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(SignInAction.ForgotPassword)
            vm.onAction(SignInAction.CreateAccount)
            assertEquals(SignInEffect.OpenForgotPassword, awaitItem())
            assertEquals(SignInEffect.OpenRegister, awaitItem())
        }
    }
}
