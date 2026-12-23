package com.edmsplus.mobile.feature.websignin

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.platform.BiometricAvailability
import com.edmsplus.mobile.core.platform.BiometricResult
import com.edmsplus.mobile.feature.websignin.common.BackupCodeExporter
import com.edmsplus.mobile.feature.websignin.common.Feedback
import com.edmsplus.mobile.feature.websignin.setup.SetupAction
import com.edmsplus.mobile.feature.websignin.setup.SetupEffect
import com.edmsplus.mobile.feature.websignin.setup.SetupError
import com.edmsplus.mobile.feature.websignin.setup.SetupStep
import com.edmsplus.mobile.feature.websignin.setup.SetupViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

class SetupViewModelTest {
    private val log = CallLog()
    private val repository = FakeRepository(log)
    private val biometric = FakeBiometric(log)
    private val clipboard = FakeClipboard()
    private val sharer = FakeSharer()

    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = SetupViewModel(repository, biometric, BackupCodeExporter(clipboard, sharer))

    private fun SetupViewModel.toCodeEntry(code: String = "NWH4-7QK2") {
        onAction(SetupAction.Continue)
        onAction(SetupAction.CodeChanged(code))
    }

    @Test
    fun `enrolment succeeds after the lock prompt and shows the backup codes`() {
        val vm = viewModel()
        vm.toCodeEntry()
        vm.onAction(SetupAction.SubmitCode)
        assertEquals(listOf("biometric", "enrol"), log.entries)
        assertEquals(SetupStep.BackupCodes, vm.state.value.step)
        assertEquals(SampleBackupCodes, vm.state.value.backupCodes)
        assertEquals("", vm.state.value.code)
        assertFalse(vm.state.value.busy)
    }

    @Test
    fun `a wrong setup code stays on the code step with the reason`() {
        repository.enrolResult = DataResult.Failure(DataError.Validation(mapOf("code" to "That setup code isn't valid.")))
        val vm = viewModel()
        vm.toCodeEntry("WRONG")
        vm.onAction(SetupAction.SubmitCode)
        assertEquals(SetupStep.EnterCode, vm.state.value.step)
        assertEquals(SetupError.InvalidCode("That setup code isn't valid."), vm.state.value.error)
        assertEquals("WRONG", vm.state.value.code)
        assertFalse(vm.state.value.busy)
    }

    @Test
    fun `a network failure is reported and the code kept`() {
        repository.enrolResult = Offline
        val vm = viewModel()
        vm.toCodeEntry()
        vm.onAction(SetupAction.SubmitCode)
        assertEquals(SetupError.Failed(DataError.Offline), vm.state.value.error)
        assertEquals(SetupStep.EnterCode, vm.state.value.step)
    }

    @Test
    fun `an empty code is refused before the lock prompt`() {
        val vm = viewModel()
        vm.onAction(SetupAction.Continue)
        vm.onAction(SetupAction.SubmitCode)
        assertEquals(SetupError.EmptyCode, vm.state.value.error)
        assertEquals(0, biometric.prompts)
    }

    @Test
    fun `a cancelled lock prompt enrols nothing`() {
        biometric.result = BiometricResult.Cancelled
        val vm = viewModel()
        vm.toCodeEntry()
        vm.onAction(SetupAction.SubmitCode)
        assertEquals(SetupError.Cancelled, vm.state.value.error)
        assertEquals(0, repository.enrolCalls)
        assertEquals("NWH4-7QK2", vm.state.value.code)
    }

    @Test
    fun `a locked out lock prompt enrols nothing`() {
        biometric.result = BiometricResult.LockedOut
        val vm = viewModel()
        vm.toCodeEntry()
        vm.onAction(SetupAction.SubmitCode)
        assertEquals(SetupError.LockedOut, vm.state.value.error)
        assertEquals(0, repository.enrolCalls)
    }

    @Test
    fun `without a screen lock set-up cannot start`() {
        biometric.availability = BiometricAvailability.NotEnrolled
        val vm = viewModel()
        assertFalse(vm.state.value.hasScreenLock)
        vm.onAction(SetupAction.Continue)
        assertEquals(SetupStep.Instruction, vm.state.value.step)
        // After the user sets a lock and checks again, it works.
        biometric.availability = BiometricAvailability.Available
        vm.onAction(SetupAction.RecheckScreenLock)
        vm.onAction(SetupAction.Continue)
        assertEquals(SetupStep.EnterCode, vm.state.value.step)
    }

    @Test
    fun `a scanned code is submitted at once`() {
        val vm = viewModel()
        vm.onAction(SetupAction.Continue)
        vm.onAction(SetupAction.QrScanned("  NWH4-7QK2 "))
        assertEquals(SetupStep.BackupCodes, vm.state.value.step)
    }

    @Test
    fun `done needs the saved box and back asks first until it is ticked`() = runTest {
        val vm = viewModel()
        vm.toCodeEntry()
        vm.onAction(SetupAction.SubmitCode)
        vm.effects.test {
            vm.onAction(SetupAction.Finish)
            expectNoEvents()
            vm.onAction(SetupAction.BackPressed)
            assertTrue(vm.state.value.confirmingLeave)
            expectNoEvents()
            vm.onAction(SetupAction.LeaveDismissed)
            assertFalse(vm.state.value.confirmingLeave)
            vm.onAction(SetupAction.SavedChecked(true))
            vm.onAction(SetupAction.Finish)
            assertEquals(SetupEffect.Close, awaitItem())
        }
    }

    @Test
    fun `leaving after confirming the prompt closes`() = runTest {
        val vm = viewModel()
        vm.toCodeEntry()
        vm.onAction(SetupAction.SubmitCode)
        vm.effects.test {
            vm.onAction(SetupAction.BackPressed)
            vm.onAction(SetupAction.LeaveConfirmed)
            assertEquals(SetupEffect.Close, awaitItem())
        }
    }

    @Test
    fun `back from the code step returns to the instruction`() {
        val vm = viewModel()
        vm.onAction(SetupAction.Continue)
        vm.onAction(SetupAction.BackPressed)
        assertEquals(SetupStep.Instruction, vm.state.value.step)
    }

    @Test
    fun `copy marks the clipboard sensitive and save writes only the codes`() = runTest {
        val vm = viewModel()
        vm.toCodeEntry()
        vm.onAction(SetupAction.SubmitCode)
        vm.effects.test {
            vm.onAction(SetupAction.CopyCodes)
            assertEquals(Feedback.Copied, assertIs<SetupEffect.Message>(awaitItem()).feedback)
            assertEquals(true, clipboard.wasSensitive)
            assertEquals("AAAA-1111\nBBBB-2222\nCCCC-3333\nDDDD-4444", clipboard.copied)
            vm.onAction(SetupAction.SaveCodes)
            assertEquals(Feedback.Saved, assertIs<SetupEffect.Message>(awaitItem()).feedback)
            assertEquals("edms-backup-codes.txt", sharer.savedName)
        }
    }
}
