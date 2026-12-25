package com.edmsplus.mobile.feature.demo

import app.cash.turbine.test
import com.edmsplus.mobile.core.datafake.DemoController
import com.edmsplus.mobile.core.datafake.Scenario
import com.edmsplus.mobile.feature.demo.controls.DemoControlsAction
import com.edmsplus.mobile.feature.demo.controls.DemoControlsEffect
import com.edmsplus.mobile.feature.demo.controls.DemoControlsViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

private class RecordingDemo : DemoController {
    override val scenario = MutableStateFlow(Scenario.Normal)
    override val currentWebSignInNumber = MutableStateFlow<String?>(null)
    val calls = mutableListOf<String>()

    override fun setScenario(scenario: Scenario) {
        this.scenario.value = scenario
        calls += "scenario:$scenario"
    }

    var webSignInSetUp = true

    override fun simulateWebSignIn(): Boolean {
        calls += "webSignIn"
        if (webSignInSetUp) currentWebSignInNumber.value = "42"
        return webSignInSetUp
    }

    override fun simulateNotification() { calls += "notification" }

    override fun clearSavedSignature() { calls += "clearSignature" }

    override fun reset() { calls += "reset" }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DemoControlsViewModelTest {
    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `choosing a scenario applies it and reports it`() = runTest {
        val demo = RecordingDemo()
        val vm = DemoControlsViewModel(demo)
        vm.effects.test {
            vm.onAction(DemoControlsAction.ChooseScenario(Scenario.Empty))
            assertEquals(DemoControlsEffect.ScenarioChanged(Scenario.Empty), awaitItem())
        }
        assertEquals(listOf("scenario:Empty"), demo.calls)
    }

    @Test
    fun `state follows the scenario and the pending web sign-in number`() = runTest {
        val demo = RecordingDemo()
        val vm = DemoControlsViewModel(demo)
        vm.state.test {
            assertEquals(Scenario.Normal, awaitItem().scenario)
            vm.onAction(DemoControlsAction.SimulateWebSignIn)
            assertEquals("42", awaitItem().webSignInNumber)
            vm.onAction(DemoControlsAction.ChooseScenario(Scenario.Error))
            assertEquals(Scenario.Error, awaitItem().scenario)
        }
    }

    @Test
    fun `simulating a web sign-in says when it is not set up`() = runTest {
        val vm = DemoControlsViewModel(RecordingDemo().apply { webSignInSetUp = false })
        vm.effects.test {
            vm.onAction(DemoControlsAction.SimulateWebSignIn)
            assertEquals(DemoControlsEffect.WebSignInNotSetUp, awaitItem())
        }
    }

    @Test
    fun `each simple action reaches the controller once`() = runTest {
        val demo = RecordingDemo()
        val vm = DemoControlsViewModel(demo)
        vm.effects.test {
            vm.onAction(DemoControlsAction.SimulateNotification)
            assertEquals(DemoControlsEffect.NotificationAdded, awaitItem())
            vm.onAction(DemoControlsAction.ClearSignature)
            assertEquals(DemoControlsEffect.SignatureCleared, awaitItem())
            vm.onAction(DemoControlsAction.ResetData)
            assertEquals(DemoControlsEffect.DataReset, awaitItem())
        }
        assertEquals(listOf("notification", "clearSignature", "reset"), demo.calls)
    }
}
