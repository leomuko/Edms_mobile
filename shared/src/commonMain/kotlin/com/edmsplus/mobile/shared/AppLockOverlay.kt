package com.edmsplus.mobile.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.navigation.AppLock
import com.edmsplus.mobile.core.navigation.EntryContributor
import com.edmsplus.mobile.core.navigation.NavKeySavedStateConfiguration

/**
 * The [AppLock] destination covering the whole window. It has a stack of its own, so it gets fresh view
 * models each time the app locks, and the tabs underneath keep theirs.
 */
@Composable
internal fun AppLockOverlay(extraEntries: List<EntryContributor>) {
    val backStack = rememberNavBackStack(NavKeySavedStateConfiguration, AppLock)
    val navigator = remember(backStack) { SignedOutNavigator(backStack) }
    val entryProvider = remember(navigator, extraEntries) { buildEntryProvider(navigator, extraEntries) }

    Box(
        Modifier
            .fillMaxSize()
            .background(EdmsTheme.colors.background)
            // Having a pointer input is enough to keep touches from the tabs underneath. It must not consume
            // them, or the lock screen's own buttons stop working.
            .pointerInput(Unit) {},
    ) {
        NavDisplay(
            backStack = backStack,
            onBack = navigator::back,
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider,
        )
    }
}

/** Invisible and unreachable by touch, keyboard focus and screen readers, but still composed. */
internal fun Modifier.hiddenWhen(hidden: Boolean): Modifier =
    if (hidden) {
        this.graphicsLayer { alpha = 0f }
            .clearAndSetSemantics {}
            .focusProperties { canFocus = false }
            .focusGroup()
    } else {
        this
    }
