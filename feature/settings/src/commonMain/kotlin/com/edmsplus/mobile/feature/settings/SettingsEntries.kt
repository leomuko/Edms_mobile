package com.edmsplus.mobile.feature.settings

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.AppLockSettings
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.Appearance
import com.edmsplus.mobile.core.navigation.MoreRoot
import com.edmsplus.mobile.core.navigation.MySignature
import com.edmsplus.mobile.core.navigation.NotificationPreferences
import com.edmsplus.mobile.core.navigation.Profile
import com.edmsplus.mobile.feature.settings.appearance.AppearanceRoute
import com.edmsplus.mobile.feature.settings.applock.AppLockRoute
import com.edmsplus.mobile.feature.settings.more.MoreRoute
import com.edmsplus.mobile.feature.settings.notifications.NotificationsRoute
import com.edmsplus.mobile.feature.settings.profile.ProfileRoute
import com.edmsplus.mobile.feature.settings.signature.SignatureRoute

/** Navigation entries owned by feature:settings: the More tab root and the screens behind it. */
fun EntryProviderScope<NavKey>.settingsEntries(navigator: AppNavigator) {
    entry<MoreRoot> { MoreRoute(navigator) }
    entry<Profile> { ProfileRoute(navigator) }
    entry<MySignature> { SignatureRoute(navigator) }
    entry<NotificationPreferences> { NotificationsRoute(navigator) }
    entry<Appearance> { AppearanceRoute(navigator) }
    entry<AppLockSettings> { AppLockRoute(navigator) }
}
