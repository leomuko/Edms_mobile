package com.edmsplus.mobile.feature.demo

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.DemoControls
import com.edmsplus.mobile.feature.demo.controls.DemoControlsRoute

/** Navigation entries owned by feature:demo. Only the demo flavor registers them. */
fun EntryProviderScope<NavKey>.demoEntries(navigator: AppNavigator) {
    entry<DemoControls> { DemoControlsRoute(onBack = navigator::back) }
}
