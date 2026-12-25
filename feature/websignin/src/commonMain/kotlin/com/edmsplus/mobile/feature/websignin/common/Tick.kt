package com.edmsplus.mobile.feature.websignin.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

private const val TICK_MILLIS = 250L

/**
 * Calls [onTick] about four times a second while the screen is on and visible, and at once on resume.
 * The ViewModel reads the clock on each tick, so no screen keeps its own countdown.
 */
@Composable
internal fun TickWhileVisible(onTick: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val current by rememberUpdatedState(onTick)
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                current()
                delay(TICK_MILLIS)
            }
        }
    }
}
