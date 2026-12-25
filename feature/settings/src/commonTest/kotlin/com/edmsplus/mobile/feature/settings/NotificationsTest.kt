package com.edmsplus.mobile.feature.settings

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.domain.profile.NotificationCategory
import com.edmsplus.mobile.core.domain.profile.QuietHours
import com.edmsplus.mobile.core.platform.NotificationPermissionStatus
import com.edmsplus.mobile.feature.settings.notifications.NotificationRules
import com.edmsplus.mobile.feature.settings.notifications.NotificationsAction
import com.edmsplus.mobile.feature.settings.notifications.NotificationsEffect
import com.edmsplus.mobile.feature.settings.notifications.NotificationsViewModel
import com.edmsplus.mobile.feature.settings.notifications.PushDecision
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalTime

class NotificationRulesTest {
    @Test
    fun turningPushOffNeverNeedsTheSystem() {
        NotificationPermissionStatus.entries.forEach {
            assertEquals(PushDecision.Apply(false), NotificationRules.pushDecision(it, false))
        }
    }

    @Test
    fun turningPushOnFollowsThePermission() {
        assertEquals(PushDecision.Apply(true), NotificationRules.pushDecision(NotificationPermissionStatus.Granted, true))
        assertEquals(PushDecision.Apply(true), NotificationRules.pushDecision(NotificationPermissionStatus.Unavailable, true))
        assertEquals(PushDecision.RequestPermission, NotificationRules.pushDecision(NotificationPermissionStatus.NotAsked, true))
        assertEquals(PushDecision.RequestPermission, NotificationRules.pushDecision(NotificationPermissionStatus.Denied, true))
        assertEquals(PushDecision.OpenSystemSettings, NotificationRules.pushDecision(NotificationPermissionStatus.Blocked, true))
    }

    @Test
    fun pushIsActiveOnlyWhenWantedAndAllowed() {
        assertTrue(NotificationRules.pushActive(prefs(), NotificationPermissionStatus.Granted))
        assertFalse(NotificationRules.pushActive(prefs(), NotificationPermissionStatus.Blocked))
        assertFalse(NotificationRules.pushActive(prefs().copy(pushEnabled = false), NotificationPermissionStatus.Granted))
    }

    @Test
    fun typesAreOffWhilePushIsOff() {
        val off = prefs().copy(pushEnabled = false)
        NotificationCategory.entries.forEach {
            assertFalse(NotificationRules.categoryActive(off, NotificationPermissionStatus.Granted, it))
        }
        assertTrue(NotificationRules.categoryActive(prefs(), NotificationPermissionStatus.Granted, NotificationCategory.TASKS))
    }

    @Test
    fun blockedSystemPermissionOffersSystemSettings() {
        assertTrue(NotificationRules.needsSystemSettings(prefs(), NotificationPermissionStatus.Blocked))
        assertTrue(NotificationRules.needsSystemSettings(prefs(), NotificationPermissionStatus.Denied))
        assertFalse(NotificationRules.needsSystemSettings(prefs().copy(pushEnabled = false), NotificationPermissionStatus.Denied))
        assertFalse(NotificationRules.needsSystemSettings(prefs(), NotificationPermissionStatus.Granted))
    }

    @Test
    fun quietHoursNeedTwoDifferentTimes() {
        assertFalse(NotificationRules.isValidQuietHours(LocalTime(22, 0), LocalTime(22, 0)))
        assertTrue(NotificationRules.isValidQuietHours(LocalTime(22, 0), LocalTime(7, 0)))
        assertTrue(NotificationRules.runsOvernight(QuietHours(true, LocalTime(22, 0), LocalTime(7, 0))))
        assertFalse(NotificationRules.runsOvernight(QuietHours(true, LocalTime(13, 0), LocalTime(14, 0))))
    }

    @Test
    fun timesAreOfferedEveryHalfHour() {
        assertEquals(48, NotificationRules.QuietTimeOptions.size)
        assertEquals("07:30", NotificationRules.format(LocalTime(7, 30)))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModelTest {
    private val preferences = FakePreferences()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun categoryAndPushChangesAreStored() {
        val vm = NotificationsViewModel(preferences)
        vm.onAction(NotificationsAction.SetCategory(NotificationCategory.MEMOS, false))
        vm.onAction(NotificationsAction.SetPush(false))
        assertEquals(false, preferences.notifications.value.categories[NotificationCategory.MEMOS])
        assertFalse(preferences.notifications.value.pushEnabled)
    }

    @Test
    fun quietHoursCanBeTurnedOnAndMoved() {
        val vm = NotificationsViewModel(preferences)
        vm.onAction(NotificationsAction.SetQuietHoursEnabled(true))
        vm.onAction(NotificationsAction.SetQuietStart(LocalTime(21, 30)))
        vm.onAction(NotificationsAction.SetQuietEnd(LocalTime(6, 0)))
        assertEquals(QuietHours(true, LocalTime(21, 30), LocalTime(6, 0)), preferences.notifications.value.quietHours)
    }

    @Test
    fun equalQuietTimesAreRefused() = runTest {
        val vm = NotificationsViewModel(preferences)
        vm.effects.test {
            vm.onAction(NotificationsAction.SetQuietStart(LocalTime(7, 0)))
            assertEquals(NotificationsEffect.QuietTimesMustDiffer, awaitItem())
        }
        assertEquals(LocalTime(22, 0), preferences.notifications.value.quietHours.start)
    }

    @Test
    fun aFailedUpdateIsReported() = runTest {
        preferences.failNext = DataError.Offline
        val vm = NotificationsViewModel(preferences)
        vm.effects.test {
            vm.onAction(NotificationsAction.SetPush(false))
            assertEquals(NotificationsEffect.Failed(DataError.Offline), awaitItem())
        }
    }
}
