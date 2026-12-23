package com.edmsplus.mobile.feature.websignin

import app.cash.turbine.test
import com.edmsplus.mobile.core.platform.BiometricResult
import com.edmsplus.mobile.feature.websignin.backup.BackupCodesAction
import com.edmsplus.mobile.feature.websignin.backup.BackupCodesUiState
import com.edmsplus.mobile.feature.websignin.backup.BackupCodesViewModel
import com.edmsplus.mobile.feature.websignin.common.BackupCodeExporter
import com.edmsplus.mobile.feature.websignin.common.Feedback
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

class BackupCodesViewModelTest {
    private val repository = FakeRepository()
    private val biometric = FakeBiometric()
    private val clipboard = FakeClipboard()
    private val sharer = FakeSharer()

    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = BackupCodesViewModel(repository, biometric, BackupCodeExporter(clipboard, sharer))

    @Test
    fun `codes stay hidden until the lock prompt succeeds`() {
        val vm = viewModel()
        assertIs<BackupCodesUiState.Locked>(vm.state.value)
        vm.onAction(BackupCodesAction.Reveal)
        assertEquals(SampleBackupCodes, assertIs<BackupCodesUiState.Showing>(vm.state.value).codes)
    }

    @Test
    fun `a cancelled prompt keeps them hidden`() = runTest {
        biometric.result = BiometricResult.Cancelled
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(BackupCodesAction.Reveal)
            assertEquals(Feedback.Cancelled, awaitItem())
        }
        assertEquals(false, (vm.state.value as BackupCodesUiState.Locked).checking)
    }

    @Test
    fun `copy is sensitive and used codes are left out`() {
        repository.backup.value = com.edmsplus.mobile.core.common.LoadState.Content(
            listOf(SampleBackupCodes[0], SampleBackupCodes[1].copy(used = true)),
        )
        val vm = viewModel()
        vm.onAction(BackupCodesAction.Reveal)
        vm.onAction(BackupCodesAction.Copy)
        assertEquals("AAAA-1111", clipboard.copied)
        assertEquals(true, clipboard.wasSensitive)
    }
}
