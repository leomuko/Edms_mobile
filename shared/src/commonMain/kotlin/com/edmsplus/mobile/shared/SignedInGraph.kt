package com.edmsplus.mobile.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.edmsplus.mobile.core.domain.home.BadgeRepository
import com.edmsplus.mobile.core.navigation.AppLockController
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.DocumentsRoot
import com.edmsplus.mobile.core.navigation.EntryContributor
import com.edmsplus.mobile.core.navigation.HomeRoot
import com.edmsplus.mobile.core.navigation.InboxRoot
import com.edmsplus.mobile.core.navigation.MoreRoot
import com.edmsplus.mobile.core.navigation.NavKeySavedStateConfiguration
import com.edmsplus.mobile.core.navigation.Tab
import com.edmsplus.mobile.core.navigation.WorkRoot
import com.edmsplus.mobile.core.ui.AppMessageHost
import com.edmsplus.mobile.feature.auth.authEntries
import com.edmsplus.mobile.feature.documents.documentsEntries
import com.edmsplus.mobile.feature.home.homeEntries
import com.edmsplus.mobile.feature.inbox.inboxEntries
import com.edmsplus.mobile.feature.messages.messagesEntries
import com.edmsplus.mobile.feature.planner.plannerEntries
import com.edmsplus.mobile.feature.settings.settingsEntries
import com.edmsplus.mobile.feature.tasks.tasksEntries
import com.edmsplus.mobile.feature.websignin.webSignInEntries
import com.edmsplus.mobile.feature.workflows.workflowsEntries
import com.edmsplus.mobile.feature.workspacetools.workspaceToolsEntries
import org.koin.compose.koinInject

private val tabRoots: Map<Tab, NavKey> = mapOf(
    Tab.Home to HomeRoot,
    Tab.Documents to DocumentsRoot,
    Tab.Inbox to InboxRoot(),
    Tab.Work to WorkRoot(),
    Tab.More to MoreRoot,
)

// Enum names are the only form that saves the same way on Android and iOS.
private val TabSaver = Saver<MutableState<Tab>, String>(
    save = { it.value.name },
    restore = { mutableStateOf(Tab.valueOf(it)) },
)

/**
 * The signed-in app: the tabs, plus the app lock above them. Each workspace is its own graph: when the
 * workspace changes, every tab stack and view model starts fresh.
 */
@Composable
internal fun SignedInGraph(graph: ShellGraph.Active, extraEntries: List<EntryContributor>) {
    val lock = koinInject<AppLockController>()
    val locked by lock.isLocked.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
        key(graph) {
            // Stays composed while locked, so its back stacks and scroll positions survive; it is only
            // made invisible, unreachable by touch, focus and TalkBack, and deaf to back.
            Tabs(locked = locked, extraEntries = extraEntries, modifier = Modifier.hiddenWhen(locked))
        }
        if (locked) AppLockOverlay(extraEntries)
    }
}

/**
 * Every tab has a back stack saved across process death. All five stacks are decorated on every
 * composition (only the selected one is displayed) so a tab keeps its scroll position and view models
 * while another tab is showing.
 */
@Composable
private fun Tabs(locked: Boolean, extraEntries: List<EntryContributor>, modifier: Modifier = Modifier) {
    val selectedTab = rememberSaveable(saver = TabSaver) { mutableStateOf(Tab.Home) }
    val stacks = Tab.entries.associateWith { tab ->
        rememberNavBackStack(NavKeySavedStateConfiguration, tabRoots.getValue(tab))
    }
    val navigator = remember(stacks) { ShellNavigator(stacks, selectedTab) }
    val entryProvider = remember(navigator, extraEntries) { buildEntryProvider(navigator, extraEntries) }

    val entriesByTab = Tab.entries.associateWith { tab ->
        rememberDecoratedNavEntries(
            backStack = stacks.getValue(tab),
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
                rememberViewModelStoreNavEntryDecorator<NavKey>(),
            ),
            entryProvider = entryProvider,
        )
    }

    // NavDisplay handles back inside a stack; this covers "other tab's root goes to Home".
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = !locked && navigator.isAtTabRoot && navigator.canGoBack,
        onBackCompleted = navigator::back,
    )

    val badgeRepository = koinInject<BadgeRepository>()
    val badges by remember(badgeRepository) { badgeRepository.counts() }.collectAsStateWithLifecycle(NoBadges)

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (navigator.isAtTabRoot) TabBar(navigator.currentTab, badges, onSelect = navigator::switchTab)
        },
    ) { innerPadding ->
        val bottom = PaddingValues(bottom = innerPadding.calculateBottomPadding())
        Box(Modifier.padding(bottom).consumeWindowInsets(bottom)) {
            NavDisplay(
                entries = entriesByTab.getValue(navigator.currentTab),
                // A locked app swallows back: the lock screen is the only thing the user may reach.
                onBack = { if (!locked) navigator.back() },
            )
            AppMessageHost(koinInject(), Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = ActionHeight))
        }
    }
}

/**
 * Every feature registers its entries here; keys nobody has built yet get [PlaceholderScreen], so the
 * graph is complete from day one. The Work root is hosted by the shell because it combines two features.
 */
internal fun buildEntryProvider(
    navigator: AppNavigator,
    extraEntries: List<EntryContributor>,
): (NavKey) -> NavEntry<NavKey> = entryProvider(
    fallback = { key -> NavEntry(key) { PlaceholderScreen(key, navigator) } },
) {
    authEntries(navigator)
    homeEntries(navigator)
    documentsEntries(navigator)
    workflowsEntries(navigator)
    inboxEntries(navigator)
    tasksEntries(navigator)
    settingsEntries(navigator)
    webSignInEntries(navigator)
    messagesEntries(navigator)
    plannerEntries(navigator)
    workspaceToolsEntries(navigator)
    extraEntries.forEach { contribute -> contribute(navigator) }

    entry<WorkRoot> { root -> WorkScreen(root, navigator) }
}

/** Height of a bottom action bar, or of a floating button and its margin. App messages sit above it, so they never cover it. */
private val ActionHeight = 72.dp
