package com.edmsplus.mobile.feature.websignin

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.BackupCodes
import com.edmsplus.mobile.core.navigation.OfflineCode
import com.edmsplus.mobile.core.navigation.WebSignInDevices
import com.edmsplus.mobile.core.navigation.WebSignInHistory
import com.edmsplus.mobile.core.navigation.WebSignInOverview
import com.edmsplus.mobile.core.navigation.WebSignInRequest
import com.edmsplus.mobile.core.navigation.WebSignInSetup
import com.edmsplus.mobile.feature.websignin.backup.BackupCodesRoute
import com.edmsplus.mobile.feature.websignin.devices.DevicesRoute
import com.edmsplus.mobile.feature.websignin.history.HistoryRoute
import com.edmsplus.mobile.feature.websignin.offline.OfflineCodeRoute
import com.edmsplus.mobile.feature.websignin.overview.OverviewRoute
import com.edmsplus.mobile.feature.websignin.request.RequestRoute
import com.edmsplus.mobile.feature.websignin.setup.SetupRoute

/** Navigation entries owned by feature:websignin: overview, set-up, the sign-in request, offline code, devices, history, backup codes. */
fun EntryProviderScope<NavKey>.webSignInEntries(navigator: AppNavigator) {
    entry<WebSignInOverview> { OverviewRoute(onBack = navigator::back, onNavigate = navigator::navigate) }
    entry<WebSignInSetup> { SetupRoute(onClose = navigator::back) }
    entry<WebSignInRequest> { key -> RequestRoute(requestId = key.requestId, onBack = navigator::back) }
    entry<OfflineCode> { OfflineCodeRoute(onBack = navigator::back) }
    entry<WebSignInDevices> { DevicesRoute(onBack = navigator::back) }
    entry<WebSignInHistory> { HistoryRoute(onBack = navigator::back) }
    entry<BackupCodes> { BackupCodesRoute(onBack = navigator::back) }
}
