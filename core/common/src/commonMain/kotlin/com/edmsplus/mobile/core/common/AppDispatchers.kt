package com.edmsplus.mobile.core.common

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

/** Injected instead of referring to [Dispatchers] directly, so tests can run on a single test dispatcher. */
interface AppDispatchers {
    val main: CoroutineDispatcher
    val default: CoroutineDispatcher
    val io: CoroutineDispatcher
}

class DefaultAppDispatchers : AppDispatchers {
    override val main: CoroutineDispatcher = Dispatchers.Main
    override val default: CoroutineDispatcher = Dispatchers.Default
    override val io: CoroutineDispatcher = Dispatchers.IO
}

/** Every role runs on [dispatcher]. Intended for tests. */
class SingleAppDispatchers(dispatcher: CoroutineDispatcher) : AppDispatchers {
    override val main = dispatcher
    override val default = dispatcher
    override val io = dispatcher
}
