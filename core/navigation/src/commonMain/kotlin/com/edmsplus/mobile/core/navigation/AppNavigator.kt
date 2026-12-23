package com.edmsplus.mobile.core.navigation

import androidx.navigation3.runtime.NavKey

/**
 * What screens may ask of navigation. Features receive this and never see back stacks.
 * Features reach each other only by passing a key from this module.
 */
interface AppNavigator {
    /** Push [key] on the current tab's back stack. Ignored when it is already on top (double taps). */
    fun navigate(key: NavKey)

    /** System back or an up arrow. */
    fun back()

    /** Select [tab], keeping its back stack. Selecting the current tab pops it to its root. */
    fun switchTab(tab: Tab)

    /**
     * Select [tab] and show [key] there. A [TabRoot] of that tab replaces the stack with the root
     * (for example Work opened on its Tasks pane); any other key is pushed on top of the tab's stack.
     */
    fun openInTab(tab: Tab, key: NavKey)
}

/**
 * Lets a build flavor or platform add destinations on top of the feature modules, for example the demo
 * controls screen. Invoked inside the shell's entry provider.
 */
typealias EntryContributor = androidx.navigation3.runtime.EntryProviderScope<NavKey>.(AppNavigator) -> Unit
