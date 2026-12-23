package com.edmsplus.mobile.feature.home

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.HomeRoot
import com.edmsplus.mobile.core.navigation.NeedsAction
import com.edmsplus.mobile.core.navigation.Notifications
import com.edmsplus.mobile.feature.home.home.HomeRoute
import com.edmsplus.mobile.feature.home.needsaction.NeedsActionRoute
import com.edmsplus.mobile.feature.home.notifications.NotificationsRoute

/** Navigation entries owned by feature:home (Home, the full "Needs your action" list and notifications). */
fun EntryProviderScope<NavKey>.homeEntries(navigator: AppNavigator) {
    entry<HomeRoot> { HomeRoute(navigator) }
    entry<NeedsAction> { NeedsActionRoute(navigator) }
    entry<Notifications> { NotificationsRoute(navigator) }
}
