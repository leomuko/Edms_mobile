package com.edmsplus.mobile.feature.websignin

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.DeviceId
import com.edmsplus.mobile.core.domain.websignin.WebSignInDevice
import com.edmsplus.mobile.core.domain.websignin.WebSignInStatus
import com.edmsplus.mobile.core.platform.BiometricAvailability
import com.edmsplus.mobile.core.platform.BiometricResult
import com.edmsplus.mobile.feature.websignin.common.Feedback
import com.edmsplus.mobile.feature.websignin.devices.DevicesAction
import com.edmsplus.mobile.feature.websignin.devices.DevicesEffect
import com.edmsplus.mobile.feature.websignin.devices.DevicesViewModel
import com.edmsplus.mobile.feature.websignin.overview.OverviewAction
import com.edmsplus.mobile.feature.websignin.overview.OverviewViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

class OverviewAndDevicesViewModelTest {
    private val log = CallLog()
    private val repository = FakeRepository(log)
    private val biometric = FakeBiometric(log)

    private val phone = WebSignInDevice(DeviceId("phone"), "This phone", "Android 16", T0, true)
    private val laptop = WebSignInDevice(DeviceId("laptop"), "Work laptop", "Windows 11", T0, false)

    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `overview combines status and devices`() {
        repository.devicesFlow.value = LoadState.Content(listOf(phone, laptop))
        val data = assertIs<LoadState.Content<*>>(OverviewViewModel(repository, biometric).state.value.data).value
        assertEquals(2, (data as com.edmsplus.mobile.feature.websignin.overview.OverviewData).deviceCount)
        assertEquals(phone, data.thisPhone)
    }

    @Test
    fun `with no connection the offline code is offered`() {
        repository.statusFlow.value = LoadState.Failed(DataError.Offline)
        repository.devicesFlow.value = LoadState.Failed(DataError.Offline)
        assertTrue(OverviewViewModel(repository, biometric).state.value.offerOfflineCode)
    }

    @Test
    fun `the offline code is not offered when access is forbidden`() {
        repository.statusFlow.value = LoadState.Failed(DataError.Forbidden)
        assertFalse(OverviewViewModel(repository, biometric).state.value.offerOfflineCode)
    }

    @Test
    fun `losing the connection offers the code only if the phone was set up`() {
        val vm = OverviewViewModel(repository, biometric)
        assertFalse(vm.state.value.offerOfflineCode)
        repository.statusFlow.value = LoadState.Failed(DataError.Offline)
        assertTrue(vm.state.value.offerOfflineCode)
        repository.statusFlow.value = LoadState.Content(WebSignInStatus(false, null))
        repository.statusFlow.value = LoadState.Failed(DataError.Offline)
        assertFalse(vm.state.value.offerOfflineCode)
    }

    @Test
    fun `turn off asks, then the lock prompt, then the repository`() = runTest {
        val vm = OverviewViewModel(repository, biometric)
        vm.onAction(OverviewAction.TurnOffClicked)
        assertTrue(vm.state.value.confirmingTurnOff)
        vm.effects.test {
            vm.onAction(OverviewAction.TurnOffConfirmed)
            assertEquals(Feedback.TurnedOff, awaitItem())
        }
        assertEquals(listOf("biometric", "turnOff"), log.entries)
        assertFalse(vm.state.value.confirmingTurnOff)
        assertFalse(vm.state.value.turningOff)
    }

    @Test
    fun `turn off is dismissed without side effects`() {
        val vm = OverviewViewModel(repository, biometric)
        vm.onAction(OverviewAction.TurnOffClicked)
        vm.onAction(OverviewAction.TurnOffDismissed)
        assertFalse(vm.state.value.confirmingTurnOff)
        assertEquals(0, repository.turnedOff)
    }

    @Test
    fun `a cancelled lock prompt leaves web sign-in on`() = runTest {
        biometric.result = BiometricResult.Cancelled
        val vm = OverviewViewModel(repository, biometric)
        vm.effects.test {
            vm.onAction(OverviewAction.TurnOffConfirmed)
            assertEquals(Feedback.Cancelled, awaitItem())
        }
        assertEquals(0, repository.turnedOff)
    }

    @Test
    fun `no screen lock means web sign-in cannot be turned off from here`() = runTest {
        biometric.availability = BiometricAvailability.NoHardware
        val vm = OverviewViewModel(repository, biometric)
        vm.effects.test {
            vm.onAction(OverviewAction.TurnOffConfirmed)
            assertEquals(Feedback.NoScreenLock, awaitItem())
        }
        assertEquals(0, repository.turnedOff)
    }

    @Test
    fun `removing another device asks first and then removes it`() = runTest {
        repository.devicesFlow.value = LoadState.Content(listOf(phone, laptop))
        val vm = DevicesViewModel(repository, biometric)
        vm.onAction(DevicesAction.RemoveClicked(laptop))
        assertEquals(laptop, vm.state.value.confirmingRemove)
        assertTrue(repository.removed.isEmpty())
        vm.effects.test {
            vm.onAction(DevicesAction.RemoveConfirmed)
            assertEquals(Feedback.DeviceRemoved, assertIs<DevicesEffect.Message>(awaitItem()).feedback)
            expectNoEvents()
        }
        assertEquals(listOf(laptop.id), repository.removed)
        assertNull(vm.state.value.confirmingRemove)
    }

    @Test
    fun `removing this phone closes the screen`() = runTest {
        repository.devicesFlow.value = LoadState.Content(listOf(phone))
        val vm = DevicesViewModel(repository, biometric)
        vm.onAction(DevicesAction.RemoveClicked(phone))
        vm.effects.test {
            vm.onAction(DevicesAction.RemoveConfirmed)
            assertIs<DevicesEffect.Message>(awaitItem())
            assertEquals(DevicesEffect.Close, awaitItem())
        }
    }

    @Test
    fun `removing this phone needs the lock prompt but another device does not`() = runTest {
        biometric.result = BiometricResult.Cancelled
        val vm = DevicesViewModel(repository, biometric)
        vm.effects.test {
            vm.onAction(DevicesAction.RemoveClicked(phone))
            vm.onAction(DevicesAction.RemoveConfirmed)
            assertEquals(Feedback.Cancelled, assertIs<DevicesEffect.Message>(awaitItem()).feedback)
            assertTrue(repository.removed.isEmpty())
            assertFalse(vm.state.value.removing)

            vm.onAction(DevicesAction.RemoveClicked(laptop))
            vm.onAction(DevicesAction.RemoveConfirmed)
            assertEquals(Feedback.DeviceRemoved, assertIs<DevicesEffect.Message>(awaitItem()).feedback)
        }
        assertEquals(listOf(laptop.id), repository.removed)
        assertEquals(1, biometric.prompts)
    }

    @Test
    fun `this phone cannot be removed without a screen lock`() = runTest {
        biometric.availability = BiometricAvailability.NoHardware
        val vm = DevicesViewModel(repository, biometric)
        vm.onAction(DevicesAction.RemoveClicked(phone))
        vm.effects.test {
            vm.onAction(DevicesAction.RemoveConfirmed)
            assertEquals(Feedback.NoScreenLock, assertIs<DevicesEffect.Message>(awaitItem()).feedback)
        }
        assertTrue(repository.removed.isEmpty())
    }

    @Test
    fun `a failed removal says why and does not close`() = runTest {
        repository.simpleResult = Offline
        repository.devicesFlow.value = LoadState.Content(listOf(phone))
        val vm = DevicesViewModel(repository, biometric)
        vm.onAction(DevicesAction.RemoveClicked(phone))
        vm.effects.test {
            vm.onAction(DevicesAction.RemoveConfirmed)
            assertEquals(Feedback.Failed(com.edmsplus.mobile.core.common.DataError.Offline), assertIs<DevicesEffect.Message>(awaitItem()).feedback)
            expectNoEvents()
        }
    }

    @Test
    fun `dismissing the remove dialog removes nothing`() {
        val vm = DevicesViewModel(repository, biometric)
        vm.onAction(DevicesAction.RemoveClicked(laptop))
        vm.onAction(DevicesAction.RemoveDismissed)
        vm.onAction(DevicesAction.RemoveConfirmed)
        assertTrue(repository.removed.isEmpty())
    }
}
