package com.edmsplus.mobile.shared

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.DocumentsRoot
import com.edmsplus.mobile.core.navigation.FileDetail
import com.edmsplus.mobile.core.navigation.Folder
import com.edmsplus.mobile.core.navigation.HomeRoot
import com.edmsplus.mobile.core.navigation.InboxRoot
import com.edmsplus.mobile.core.navigation.MemoDetail
import com.edmsplus.mobile.core.navigation.MoreRoot
import com.edmsplus.mobile.core.navigation.Notifications
import com.edmsplus.mobile.core.navigation.Register
import com.edmsplus.mobile.core.navigation.SignIn
import com.edmsplus.mobile.core.navigation.Tab
import com.edmsplus.mobile.core.navigation.TaskDetail
import com.edmsplus.mobile.core.navigation.WorkPane
import com.edmsplus.mobile.core.navigation.WorkRoot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShellNavigatorTest {
    private val stacks: Map<Tab, MutableList<NavKey>> = mapOf(
        Tab.Home to mutableListOf(HomeRoot),
        Tab.Documents to mutableListOf(DocumentsRoot),
        Tab.Inbox to mutableListOf(InboxRoot()),
        Tab.Work to mutableListOf(WorkRoot()),
        Tab.More to mutableListOf(MoreRoot),
    )
    private val tab = mutableStateOf(Tab.Home)
    private val navigator = ShellNavigator(stacks, tab)

    private fun stack(tab: Tab) = stacks.getValue(tab).toList()

    @Test
    fun startsAtHomeRootWithBarShownAndNothingToGoBackTo() {
        assertEquals(Tab.Home, navigator.currentTab)
        assertTrue(navigator.isAtTabRoot)
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun navigatePushesOnCurrentTabAndHidesTheBar() {
        navigator.navigate(Notifications)
        assertEquals(listOf<NavKey>(HomeRoot, Notifications), stack(Tab.Home))
        assertFalse(navigator.isAtTabRoot)
        assertTrue(navigator.canGoBack)
    }

    @Test
    fun navigatingToTheKeyAlreadyOnTopIsIgnored() {
        navigator.navigate(Notifications)
        navigator.navigate(Notifications)
        assertEquals(2, stack(Tab.Home).size)
    }

    @Test
    fun backPopsBeforeAnythingElse() {
        navigator.navigate(Notifications)
        navigator.back()
        assertEquals(listOf<NavKey>(HomeRoot), stack(Tab.Home))
        assertEquals(Tab.Home, navigator.currentTab)
    }

    @Test
    fun switchingTabsKeepsEachBackStack() {
        navigator.navigate(Notifications)
        navigator.switchTab(Tab.Documents)
        navigator.navigate(Folder("f1"))
        navigator.navigate(FileDetail("a"))

        navigator.switchTab(Tab.Home)
        assertEquals(listOf<NavKey>(HomeRoot, Notifications), stack(Tab.Home))
        navigator.switchTab(Tab.Documents)
        assertEquals(listOf<NavKey>(DocumentsRoot, Folder("f1"), FileDetail("a")), stack(Tab.Documents))
    }

    @Test
    fun selectingTheCurrentTabPopsToItsRoot() {
        navigator.switchTab(Tab.Documents)
        navigator.navigate(Folder("f1"))
        navigator.navigate(FileDetail("a"))
        navigator.switchTab(Tab.Documents)
        assertEquals(listOf<NavKey>(DocumentsRoot), stack(Tab.Documents))
        assertEquals(Tab.Documents, navigator.currentTab)
    }

    @Test
    fun backAtAnotherTabsRootGoesHomeAndKeepsThatTabsRoot() {
        navigator.switchTab(Tab.Inbox)
        assertTrue(navigator.canGoBack)
        navigator.back()
        assertEquals(Tab.Home, navigator.currentTab)
        assertEquals(listOf<NavKey>(InboxRoot()), stack(Tab.Inbox))
    }

    @Test
    fun backFromDeepInAnotherTabPopsThatTabFirstThenGoesHome() {
        navigator.switchTab(Tab.Inbox)
        navigator.navigate(MemoDetail("m1"))
        navigator.back()
        assertEquals(Tab.Inbox, navigator.currentTab)
        navigator.back()
        assertEquals(Tab.Home, navigator.currentTab)
        navigator.back()
        assertEquals(Tab.Home, navigator.currentTab)
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun openInTabSelectsTheTabAndPushesTheKey() {
        navigator.openInTab(Tab.Inbox, MemoDetail("m9"))
        assertEquals(Tab.Inbox, navigator.currentTab)
        assertEquals(listOf<NavKey>(InboxRoot(), MemoDetail("m9")), stack(Tab.Inbox))
    }

    @Test
    fun openInTabWithItsOwnRootReplacesTheStack() {
        navigator.switchTab(Tab.Work)
        navigator.navigate(TaskDetail("t1"))
        navigator.openInTab(Tab.Work, WorkRoot(WorkPane.Tasks))
        assertEquals(listOf<NavKey>(WorkRoot(WorkPane.Tasks)), stack(Tab.Work))
    }

    @Test
    fun navigatingToATabRootActsLikeOpenInTab() {
        navigator.navigate(DocumentsRoot)
        assertEquals(Tab.Documents, navigator.currentTab)
        assertEquals(listOf<NavKey>(DocumentsRoot), stack(Tab.Documents))
    }

    @Test
    fun signedOutNavigatorStacksAndPopsButNeverBelowItsRoot() {
        val signedOutStack = mutableListOf<NavKey>(SignIn)
        val signedOut = SignedOutNavigator(signedOutStack)
        signedOut.navigate(Register)
        signedOut.navigate(Register)
        assertEquals(listOf<NavKey>(SignIn, Register), signedOutStack)

        signedOut.switchTab(Tab.More)
        signedOut.openInTab(Tab.More, MoreRoot)
        assertEquals(listOf<NavKey>(SignIn, Register), signedOutStack)

        signedOut.back()
        signedOut.back()
        assertEquals(listOf<NavKey>(SignIn), signedOutStack)
    }
}
