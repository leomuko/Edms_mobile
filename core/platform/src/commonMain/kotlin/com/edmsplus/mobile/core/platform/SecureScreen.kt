package com.edmsplus.mobile.core.platform

import androidx.compose.runtime.Composable

/**
 * Blocks screenshots, recents thumbnails and screen recording while it is in the composition and [enabled].
 * Pass `enabled = !appInfo.isDemo` so QA can capture demo builds. No-op on iOS.
 */
@Composable
expect fun SecureScreen(enabled: Boolean = true)
