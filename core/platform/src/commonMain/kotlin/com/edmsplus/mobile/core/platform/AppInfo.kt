package com.edmsplus.mobile.core.platform

/** Facts about the running build. [isDemo] is true for the dummy-data flavor (screenshots allowed, demo controls shown). */
data class AppInfo(
    val versionName: String,
    val versionCode: Long,
    val isDemo: Boolean,
)
