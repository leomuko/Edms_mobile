package com.edmsplus.mobile.core.navigation

import kotlinx.serialization.Serializable

/** feature:settings. Switching workspace reuses [SelectWorkspace]. */
@Serializable
data object MoreRoot : TabRoot {
    override val tab: Tab get() = Tab.More
}

@Serializable
data object Profile : EdmsKey

@Serializable
data object MySignature : EdmsKey

@Serializable
data object NotificationPreferences : EdmsKey

@Serializable
data object Appearance : EdmsKey

@Serializable
data object AppLockSettings : EdmsKey
