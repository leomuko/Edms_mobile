package com.edmsplus.mobile.feature.websignin

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.websignin.ApprovalOutcome
import com.edmsplus.mobile.core.platform.BiometricAvailability
import com.edmsplus.mobile.core.platform.BiometricResult
import com.edmsplus.mobile.feature.websignin.request.RequestAction
import com.edmsplus.mobile.feature.websignin.request.RequestEnd
import com.edmsplus.mobile.feature.websignin.request.RequestNotice
import com.edmsplus.mobile.feature.websignin.request.RequestPhase
import com.edmsplus.mobile.feature.websignin.request.RequestUiState
import com.edmsplus.mobile.feature.websignin.request.RequestViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

class RequestViewModelTest {
    private val log = CallLog()
    private val repository = FakeRepository(log)
    private val biometric = FakeBiometric(log)
    private val clock = TestClock()

    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = RequestViewModel("req-1", repository, biometric, clock)

    private fun RequestViewModel.active() = assertIs<RequestUiState.Active>(state.value)

    private fun RequestViewModel.type(digits: String) = onAction(RequestAction.DigitsChanged(digits))

    @Test
    fun `approve is not possible without two digits`() {
        val vm = viewModel()
        assertFalse(vm.active().canApprove)
        vm.type("4")
        assertFalse(vm.active().canApprove)
        vm.onAction(RequestAction.Approve)
        assertEquals(0, biometric.prompts)
        assertEquals(0, repository.approveCalls)
    }

    @Test
    fun `only digits are kept and at most two`() {
        val vm = viewModel()
        vm.type("4a7 9")
        assertEquals("47", vm.active().digits)
    }

    @Test
    fun `order is number then lock prompt then repository`() {
        val vm = viewModel()
        vm.type("47")
        vm.onAction(RequestAction.Approve)
        assertEquals(listOf("biometric", "approve"), log.entries)
        assertEquals("47", repository.approvedNumber)
        assertEquals(RequestEnd.Approved, assertIs<RequestUiState.Ended>(vm.state.value).end)
    }

    @Test
    fun `a wrong number reports tries left and clears the field`() {
        repository.approvals = mutableListOf(DataResult.Success(ApprovalOutcome.WrongNumber(2)))
        val vm = viewModel()
        vm.type("11")
        vm.onAction(RequestAction.Approve)
        val state = vm.active()
        assertEquals("", state.digits)
        assertEquals(RequestNotice.WrongNumber(2), state.notice)
        assertEquals(2, state.request.attemptsLeft)
        assertEquals(RequestPhase.Idle, state.phase)
    }

    @Test
    fun `the third wrong number cancels the request`() {
        repository.approvals = mutableListOf(
            DataResult.Success(ApprovalOutcome.WrongNumber(2)),
            DataResult.Success(ApprovalOutcome.WrongNumber(1)),
            DataResult.Success(ApprovalOutcome.Cancelled),
        )
        val vm = viewModel()
        repeat(3) {
            vm.type("11")
            vm.onAction(RequestAction.Approve)
        }
        assertEquals(RequestEnd.Cancelled, assertIs<RequestUiState.Ended>(vm.state.value).end)
        assertEquals(3, repository.approveCalls)
    }

    @Test
    fun `a cancelled lock prompt keeps the number and the request open`() {
        biometric.result = BiometricResult.Cancelled
        val vm = viewModel()
        vm.type("47")
        vm.onAction(RequestAction.Approve)
        val state = vm.active()
        assertEquals("47", state.digits)
        assertEquals(RequestNotice.BiometricCancelled, state.notice)
        assertEquals(RequestPhase.Idle, state.phase)
        assertEquals(0, repository.approveCalls)
        // A second try works.
        biometric.result = BiometricResult.Success
        vm.onAction(RequestAction.Approve)
        assertEquals(1, repository.approveCalls)
    }

    @Test
    fun `a locked out lock prompt keeps the number and says so`() {
        biometric.result = BiometricResult.LockedOut
        val vm = viewModel()
        vm.type("47")
        vm.onAction(RequestAction.Approve)
        assertEquals(RequestNotice.LockedOut, vm.active().notice)
        assertEquals("47", vm.active().digits)
        assertEquals(0, repository.approveCalls)
    }

    @Test
    fun `a phone without a screen lock cannot approve`() {
        biometric.availability = BiometricAvailability.NotEnrolled
        val vm = viewModel()
        vm.type("47")
        assertFalse(vm.active().hasScreenLock)
        assertFalse(vm.active().canApprove)
        vm.onAction(RequestAction.Approve)
        assertEquals(0, biometric.prompts)
        assertEquals(0, repository.approveCalls)
    }

    @Test
    fun `the countdown comes from the expiry time`() {
        val vm = viewModel()
        vm.onAction(RequestAction.Tick)
        assertEquals(60, vm.active().secondsLeft)
        clock.advance(45)
        vm.onAction(RequestAction.Tick)
        assertEquals(15, vm.active().secondsLeft)
        assertEquals(0.25f, vm.active().fraction)
    }

    @Test
    fun `the request expires while the screen is open`() {
        val vm = viewModel()
        vm.type("47")
        clock.advance(60)
        vm.onAction(RequestAction.Tick)
        assertEquals(RequestEnd.Expired, assertIs<RequestUiState.Ended>(vm.state.value).end)
        vm.onAction(RequestAction.Approve)
        assertEquals(0, biometric.prompts)
    }

    @Test
    fun `after the app was in the background the first tick shows the right state`() {
        val vm = viewModel()
        clock.advance(300)
        vm.onAction(RequestAction.Tick)
        assertEquals(RequestEnd.Expired, assertIs<RequestUiState.Ended>(vm.state.value).end)
    }

    @Test
    fun `expiry while the lock prompt is open closes it without approving`() {
        biometric.gate = CompletableDeferred()
        val vm = viewModel()
        vm.type("47")
        vm.onAction(RequestAction.Approve)
        assertEquals(RequestPhase.Approving, vm.active().phase)
        clock.advance(61)
        vm.onAction(RequestAction.Tick)
        assertEquals(RequestEnd.Expired, assertIs<RequestUiState.Ended>(vm.state.value).end)
        assertEquals(0, repository.approveCalls)
    }

    @Test
    fun `a lock prompt that succeeds after expiry does not approve`() {
        val gate = CompletableDeferred<BiometricResult>()
        biometric.gate = gate
        val vm = viewModel()
        vm.type("47")
        vm.onAction(RequestAction.Approve)
        // The clock passes expiry, but no tick has arrived yet; the user finishes the prompt.
        clock.advance(61)
        gate.complete(BiometricResult.Success)
        assertEquals(0, repository.approveCalls)
        assertEquals(RequestEnd.Expired, assertIs<RequestUiState.Ended>(vm.state.value).end)
    }

    @Test
    fun `a second tap while approving is ignored`() {
        biometric.gate = CompletableDeferred()
        val vm = viewModel()
        vm.type("47")
        vm.onAction(RequestAction.Approve)
        vm.onAction(RequestAction.Approve)
        assertEquals(1, biometric.prompts)
    }

    @Test
    fun `a failed repository call keeps the number so the user can retry`() {
        repository.approvals = mutableListOf(Offline)
        val vm = viewModel()
        vm.type("47")
        vm.onAction(RequestAction.Approve)
        val state = vm.active()
        assertEquals("47", state.digits)
        assertEquals(RequestNotice.Failed(DataError.Offline), state.notice)
    }

    @Test
    fun `just deny ends the request without a report`() {
        val vm = viewModel()
        vm.onAction(RequestAction.NotMeClicked)
        assertTrue(vm.active().choosingDeny)
        vm.onAction(RequestAction.JustDeny)
        assertEquals(1, repository.denied)
        assertEquals(0, repository.reported)
        assertEquals(RequestEnd.Denied, assertIs<RequestUiState.Ended>(vm.state.value).end)
    }

    @Test
    fun `deny and report records the report`() {
        val vm = viewModel()
        vm.onAction(RequestAction.NotMeClicked)
        vm.onAction(RequestAction.DenyAndReport)
        assertEquals(1, repository.reported)
        assertEquals(RequestEnd.Reported, assertIs<RequestUiState.Ended>(vm.state.value).end)
    }

    @Test
    fun `the deny sheet can be dismissed`() {
        val vm = viewModel()
        vm.onAction(RequestAction.NotMeClicked)
        vm.onAction(RequestAction.NotMeDismissed)
        assertFalse(vm.active().choosingDeny)
    }

    @Test
    fun `a request that could not be loaded shows the failure`() {
        repository.request.value = LoadState.Failed(DataError.NotFound)
        val vm = viewModel()
        assertEquals(DataError.NotFound, assertIs<RequestUiState.Failed>(vm.state.value).error)
        assertNull((vm.state.value as? RequestUiState.Active))
    }
}
