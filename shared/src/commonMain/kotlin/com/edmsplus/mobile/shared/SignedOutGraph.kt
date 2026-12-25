package com.edmsplus.mobile.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.edmsplus.mobile.core.navigation.EntryContributor
import com.edmsplus.mobile.core.navigation.NavKeySavedStateConfiguration
import com.edmsplus.mobile.core.navigation.SelectWorkspace
import com.edmsplus.mobile.core.navigation.SignIn

/**
 * Sign-in, registration and workspace selection. Starts at SignIn, or at workspace selection when a user
 * is signed in but has not chosen an organization. A change of [graph] starts a fresh stack.
 */
@Composable
internal fun SignedOutGraph(graph: ShellGraph, extraEntries: List<EntryContributor>) {
    key(graph) {
        val root: NavKey = if (graph == ShellGraph.NeedsWorkspace) SelectWorkspace() else SignIn
        val backStack = rememberNavBackStack(NavKeySavedStateConfiguration, root)
        val navigator = remember(backStack) { SignedOutNavigator(backStack) }
        val entryProvider = remember(navigator, extraEntries) { buildEntryProvider(navigator, extraEntries) }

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
