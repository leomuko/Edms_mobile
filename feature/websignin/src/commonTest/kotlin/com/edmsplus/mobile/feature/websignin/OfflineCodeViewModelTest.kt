package com.edmsplus.mobile.feature.websignin

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.websignin.OfflineCode
import com.edmsplus.mobile.core.domain.websignin.WebSignInStatus
import com.edmsplus.mobile.feature.websignin.common.Feedback
import com.edmsplus.mobile.feature.websignin.common.groupCode
import com.edmsplus.mobile.feature.websignin.common.spokenDigits
import com.edmsplus.mobile.feature.websignin.offline.OfflineCodeAction
import com.edmsplus.mobile.feature.websignin.offline.OfflineCodeUiState
import com.edmsplus.mobile.feature.websignin.offline.OfflineCodeViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

class OfflineCodeViewModelTest {
    private val repository = FakeRepository()
    private val clipboard = FakeClipboard()
    // 20 seconds into a 30-second window.
    private val windowEnd: Instant = T0 + 10.seconds
    private val clock = TestClock(T0)

    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = OfflineCodeViewModel(repository, clipboard, clock)

    @Test
    fun `nothing shows until the first code arrives`() {
        assertEquals(OfflineCodeUiState.Loading, viewModel().state.value)
    }

    @Test
    fun `the code shows with no connection and says set-up was not checked`() {
        repository.statusFlow.value = LoadState.Failed(DataError.Offline)
        val vm = viewModel()
        repository.offline.tryEmit(OfflineCode("482913", windowEnd, 30))
        assertEquals(true, assertIs<OfflineCodeUiState.Showing>(vm.state.value).unverified)
    }

    @Test
    fun `the code does not wait for the set-up status`() {
        repository.statusFlow.value = LoadState.Loading
        val vm = viewModel()
        repository.offline.tryEmit(OfflineCode("482913", windowEnd, 30))
        assertEquals(false, assertIs<OfflineCodeUiState.Showing>(vm.state.value).unverified)
    }

    @Test
    fun `a phone known to be off shows no code`() {
        repository.statusFlow.value = LoadState.Content(WebSignInStatus(false, null))
        val vm = viewModel()
        repository.offline.tryEmit(OfflineCode("482913", windowEnd, 30))
        assertEquals(OfflineCodeUiState.NotSetUp, vm.state.value)
        vm.onAction(OfflineCodeAction.Copy)
        assertEquals(null, clipboard.copied)
    }

    @Test
    fun `the countdown comes from the code's end time`() {
        val vm = viewModel()
        repository.offline.tryEmit(OfflineCode("482913", windowEnd, 30))
        val showing = assertIs<OfflineCodeUiState.Showing>(vm.state.value)
        assertEquals("482913", showing.code)
        assertEquals(10, showing.secondsLeft)
        clock.advance(4)
        vm.onAction(OfflineCodeAction.Tick)
        assertEquals(6, assertIs<OfflineCodeUiState.Showing>(vm.state.value).secondsLeft)
    }

    @Test
    fun `the code is hidden at the 30-second edge until the next one arrives`() {
        val vm = viewModel()
        repository.offline.tryEmit(OfflineCode("482913", windowEnd, 30))
        clock.advance(9)
        vm.onAction(OfflineCodeAction.Tick)
        assertEquals(1, assertIs<OfflineCodeUiState.Showing>(vm.state.value).secondsLeft)
        // The edge: the old code is no longer valid, so it is no longer shown.
        clock.advance(1)
        vm.onAction(OfflineCodeAction.Tick)
        assertEquals(OfflineCodeUiState.Refreshing, vm.state.value)
        // The next code replaces it.
        repository.offline.tryEmit(OfflineCode("105732", windowEnd + 30.seconds, 30))
        val next = assertIs<OfflineCodeUiState.Showing>(vm.state.value)
        assertEquals("105732", next.code)
        assertEquals(30, next.secondsLeft)
        assertEquals(1f, next.fraction)
    }

    @Test
    fun `the first tick after a long time in the background is right`() {
        val vm = viewModel()
        repository.offline.tryEmit(OfflineCode("482913", windowEnd, 30))
        clock.advance(500)
        vm.onAction(OfflineCodeAction.Tick)
        assertEquals(OfflineCodeUiState.Refreshing, vm.state.value)
    }

    @Test
    fun `copy marks the clipboard sensitive and only works while a code shows`() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(OfflineCodeAction.Copy)
            expectNoEvents()
            repository.offline.tryEmit(OfflineCode("482913", windowEnd, 30))
            vm.onAction(OfflineCodeAction.Copy)
            assertEquals("482913", clipboard.copied)
            assertEquals(true, clipboard.wasSensitive)
            assertEquals(Feedback.Copied, awaitItem())
        }
    }

    @Test
    fun `no snackbar when the system confirms the copy`() = runTest {
        clipboard.showsSystemConfirmation = true
        val vm = viewModel()
        repository.offline.tryEmit(OfflineCode("482913", windowEnd, 30))
        vm.effects.test {
            vm.onAction(OfflineCodeAction.Copy)
            expectNoEvents()
        }
    }

    @Test
    fun `the code is grouped for sight and spelled for TalkBack`() {
        assertEquals("482 913", groupCode("482913"))
        assertEquals("4 8 2 9 1 3", spokenDigits("482913"))
    }
}
