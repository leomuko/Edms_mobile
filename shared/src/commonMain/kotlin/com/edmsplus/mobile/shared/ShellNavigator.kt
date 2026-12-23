package com.edmsplus.mobile.shared

import androidx.compose.runtime.MutableState
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.Tab
import com.edmsplus.mobile.core.navigation.TabRoot

/**
 * Back-stack rules for the signed-in graph, kept free of UI so they can be unit tested.
 *
 * - Each [Tab] owns a stack whose first element is its root. Stacks survive tab switches.
 * - The bottom bar is shown only while the current stack holds just its root ([isAtTabRoot]).
 * - Selecting the current tab again pops it to its root.
 * - Back pops the current stack; at a tab root it goes to the Home tab; at Home's root it is not handled
 *   (the system then leaves the app).
 *
 * [stacks] are mutable lists the caller keeps saveable (see `rememberNavBackStack`).
 */
class ShellNavigator(
    private val stacks: Map<Tab, MutableList<NavKey>>,
    private val selectedTab: MutableState<Tab>,
) : AppNavigator {
    val currentTab: Tab get() = selectedTab.value

    private val currentStack: MutableList<NavKey> get() = stacks.getValue(currentTab)

    val isAtTabRoot: Boolean get() = currentStack.size <= 1

    /** True when [back] would do something, so a back handler should stay enabled. */
    val canGoBack: Boolean get() = !isAtTabRoot || currentTab != Tab.Home

    override fun navigate(key: NavKey) {
        if (key is TabRoot) {
            openInTab(key.tab, key)
            return
        }
        push(currentStack, key)
    }

    override fun back() {
        when {
            !isAtTabRoot -> currentStack.removeLastOrNull()
            currentTab != Tab.Home -> selectedTab.value = Tab.Home
        }
    }

    override fun switchTab(tab: Tab) {
        if (tab == currentTab) popToRoot(tab) else selectedTab.value = tab
    }

    override fun openInTab(tab: Tab, key: NavKey) {
        selectedTab.value = tab
        val stack = stacks.getValue(tab)
        if (key is TabRoot && key.tab == tab) {
            stack.clear()
            stack.add(key)
        } else {
            push(stack, key)
        }
    }

    private fun popToRoot(tab: Tab) {
        val stack = stacks.getValue(tab)
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    // A double tap must not stack the same screen twice.
    private fun push(stack: MutableList<NavKey>, key: NavKey) {
        if (stack.lastOrNull() != key) stack.add(key)
    }
}

/** Navigation for the signed-out graph: one stack, no tabs. */
class SignedOutNavigator(private val stack: MutableList<NavKey>) : AppNavigator {
    override fun navigate(key: NavKey) {
        if (stack.lastOrNull() != key) stack.add(key)
    }

    override fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    /** Tabs do not exist before sign-in. */
    override fun switchTab(tab: Tab) = Unit

    override fun openInTab(tab: Tab, key: NavKey) = Unit
}
