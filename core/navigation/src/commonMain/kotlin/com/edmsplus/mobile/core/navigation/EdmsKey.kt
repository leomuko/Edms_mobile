package com.edmsplus.mobile.core.navigation

import androidx.navigation3.runtime.NavKey

/**
 * Every destination in the app. Sealed so the shell can be exhaustive and a test can check that
 * [NavKeySerializersModule] lists every key. Arguments are ids as strings, never whole objects.
 * Sheets and dialogs that belong to one screen are not keys.
 */
sealed interface EdmsKey : NavKey

/** Root of a bottom-bar tab. Where the bar shows is decided by position in the stack, not by this type. */
sealed interface TabRoot : EdmsKey {
    val tab: Tab
}
