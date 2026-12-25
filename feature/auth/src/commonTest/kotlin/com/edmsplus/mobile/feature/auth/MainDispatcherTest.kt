package com.edmsplus.mobile.feature.auth

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/**
 * Base for ViewModel tests: `viewModelScope` runs on the test scheduler, so `runTest` with
 * [dispatcher] controls virtual time and `advanceUntilIdle` settles launched work.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal abstract class MainDispatcherTest {
    protected val dispatcher: TestDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun installMain() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun removeMain() = Dispatchers.resetMain()
}
