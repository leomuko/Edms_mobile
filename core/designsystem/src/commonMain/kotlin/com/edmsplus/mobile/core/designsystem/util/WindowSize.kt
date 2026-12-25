package com.edmsplus.mobile.core.designsystem.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp

/** Below this a fixed header leaves no room for a list. Same limit as Material's compact height class. */
private val CompactHeight = 480.dp

/** True for a phone in landscape. Let headers scroll with the list instead of pinning them above it. */
@Composable
fun isCompactHeight(): Boolean {
    val height = LocalWindowInfo.current.containerSize.height
    return with(LocalDensity.current) { height.toDp() } < CompactHeight
}

/** Text is so large that two buttons side by side would have to break their labels. */
@Composable
fun isLargeText(): Boolean = LocalDensity.current.fontScale >= 1.5f
