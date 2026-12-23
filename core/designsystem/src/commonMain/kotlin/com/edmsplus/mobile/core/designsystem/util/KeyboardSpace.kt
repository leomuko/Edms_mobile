package com.edmsplus.mobile.core.designsystem.util

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity

/** The window is short and the keyboard is up: a pinned bottom bar would leave no room for the field. */
@Composable
internal fun isKeyboardCrowding(): Boolean = isCompactHeight() && WindowInsets.ime.getBottom(LocalDensity.current) > 0

/** The scaffold's [padding], plus room for the keyboard where the bottom bar has not already made it. For screens with fields. */
fun Modifier.aboveKeyboard(padding: PaddingValues): Modifier = padding(padding).consumeWindowInsets(padding).imePadding()

/** Scrolls the whole field, not only its cursor line, into view while it has focus and the keyboard moves. */
@Composable
internal fun Modifier.visibleWhenFocused(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, keyboard) {
        if (focused) {
            // Wait for the layout to shrink to the new keyboard height before scrolling.
            withFrameNanos {}
            requester.bringIntoView()
        }
    }
    return bringIntoViewRequester(requester).onFocusChanged { focused = it.hasFocus }
}
