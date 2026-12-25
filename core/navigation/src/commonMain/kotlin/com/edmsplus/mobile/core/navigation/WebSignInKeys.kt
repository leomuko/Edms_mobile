package com.edmsplus.mobile.core.navigation

import kotlinx.serialization.Serializable

/** feature:websignin. Screens F2 (codes), F3 and F4 block screenshots outside the demo build. */
@Serializable
data object WebSignInOverview : EdmsKey

@Serializable
data object WebSignInSetup : EdmsKey

/** "Are you trying to sign in?". Opens from Home and from the notification. */
@Serializable
data class WebSignInRequest(val requestId: String) : EdmsKey

@Serializable
data object OfflineCode : EdmsKey

@Serializable
data object WebSignInDevices : EdmsKey

@Serializable
data object WebSignInHistory : EdmsKey

@Serializable
data object BackupCodes : EdmsKey
