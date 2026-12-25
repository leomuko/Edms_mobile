package com.edmsplus.mobile.feature.inbox.testing

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain

/** The clock every ViewModel test uses, so "overdue" and "Saved" do not depend on the day the tests run. */
object FixedClock : Clock {
    override fun now(): Instant = Now
}

/** Runs ViewModels on a test main dispatcher, so `viewModelScope` work happens at once and delays are virtual. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class ViewModelTest {
    @BeforeTest
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    /** Lets a debounce expire. */
    fun TestScope.pass(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }
}
