package com.edmsplus.mobile.feature.home.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay

/** Calls [onTick] when the screen comes to the front and then every minute until it leaves. */
@Composable
internal fun EveryMinuteWhileVisible(onTick: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val tick by rememberUpdatedState(onTick)
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                tick()
                delay(1.minutes)
            }
        }
    }
}
