package com.edmsplus.mobile.core.navigation

import kotlinx.serialization.Serializable

/** feature:home. */
@Serializable
data object HomeRoot : TabRoot {
    override val tab: Tab get() = Tab.Home
}

/** Full "Needs your action" list. */
@Serializable
data object NeedsAction : EdmsKey

@Serializable
data object Notifications : EdmsKey
