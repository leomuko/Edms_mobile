package com.edmsplus.mobile.feature.settings

import app.cash.turbine.test
import com.edmsplus.mobile.core.domain.profile.AppTheme
import com.edmsplus.mobile.core.navigation.Appearance
import com.edmsplus.mobile.core.navigation.CreateSignature
import com.edmsplus.mobile.core.navigation.SelectWorkspace
import com.edmsplus.mobile.core.platform.AppInfo
import com.edmsplus.mobile.core.platform.OpenUrlResult
import com.edmsplus.mobile.feature.settings.appearance.AppearanceAction
import com.edmsplus.mobile.feature.settings.appearance.AppearanceViewModel
import com.edmsplus.mobile.feature.settings.more.MoreAction
import com.edmsplus.mobile.feature.settings.more.MoreEffect
import com.edmsplus.mobile.feature.settings.more.MoreViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class AppearanceViewModelTest {
    private val preferences = FakePreferences()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun startsOnTheStoredTheme() {
        assertEquals(AppTheme.SYSTEM, AppearanceViewModel(preferences).state.value.theme)
    }

    @Test
    fun choosingAThemeStoresItAtOnce() {
        val vm = AppearanceViewModel(preferences)
        vm.onAction(AppearanceAction.Select(AppTheme.DARK))
        assertEquals(AppTheme.DARK, vm.state.value.theme)
        assertEquals(AppTheme.DARK, preferences.appPreferences.value.theme)
        vm.onAction(AppearanceAction.Select(AppTheme.LIGHT))
        assertEquals(AppTheme.LIGHT, preferences.appPreferences.value.theme)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MoreViewModelTest {
    private val session = FakeSession()
    private val urls = FakeUrlOpener()
    private val preferences = FakePreferences()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(demo: Boolean = false, webSignIn: Boolean = true) = MoreViewModel(
        session, FakeProfiles(), preferences, FakeWebSignIn(webSignIn), AppInfo("1.0.0", 1, demo), urls,
    )

    @Test
    fun profileCardShowsNameJobTitleAndWorkspace() {
        val state = viewModel().state.value
        assertEquals("Amara Okello", state.name)
        assertEquals("Operations Manager", state.jobTitle)
        assertEquals("Northwind Holdings", state.workspaceName)
        assertEquals("1.0.0", state.versionName)
    }

    @Test
    fun demoControlsAreOnlyOfferedInTheDemoBuild() {
        assertTrue(viewModel(demo = true).state.value.isDemo)
        assertFalse(viewModel(demo = false).state.value.isDemo)
    }

    @Test
    fun webSignInAndAppLockShowTheirState() = runTest {
        assertEquals(true, viewModel(webSignIn = true).state.value.webSignInOn)
        assertEquals(false, viewModel(webSignIn = false).state.value.webSignInOn)
        preferences.setBiometricLock(true)
        assertTrue(viewModel().state.value.appLockOn)
    }

    @Test
    fun rowsNavigateToTheirKeys() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(MoreAction.Open(SelectWorkspace(fromSettings = true)))
            assertEquals(MoreEffect.Navigate(SelectWorkspace(fromSettings = true)), awaitItem())
            vm.onAction(MoreAction.Open(Appearance))
            assertEquals(MoreEffect.Navigate(Appearance), awaitItem())
            vm.onAction(MoreAction.Open(CreateSignature()))
            assertEquals(MoreEffect.Navigate(CreateSignature()), awaitItem())
        }
    }

    @Test
    fun signOutAsksFirstAndCancelKeepsTheSession() {
        val vm = viewModel()
        vm.onAction(MoreAction.AskSignOut)
        assertTrue(vm.state.value.confirmingSignOut)
        vm.onAction(MoreAction.CancelSignOut)
        assertFalse(vm.state.value.confirmingSignOut)
        assertFalse(session.signedOut)
    }

    @Test
    fun confirmingSignOutEndsTheSession() {
        val vm = viewModel()
        vm.onAction(MoreAction.AskSignOut)
        vm.onAction(MoreAction.ConfirmSignOut)
        assertTrue(session.signedOut)
        assertFalse(vm.state.value.confirmingSignOut)
    }

    @Test
    fun helpOpensTheBrowserAndAMissingBrowserIsReported() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(MoreAction.OpenHelp)
            expectNoEvents()
            urls.result = OpenUrlResult.NoAppAvailable
            vm.onAction(MoreAction.OpenWeb)
            assertEquals(MoreEffect.NoBrowser, awaitItem())
        }
        assertEquals(2, urls.opened.size)
        assertNull(urls.opened.firstOrNull { !it.startsWith("https://") })
    }
}
