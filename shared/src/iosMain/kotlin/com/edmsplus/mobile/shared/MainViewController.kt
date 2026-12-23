package com.edmsplus.mobile.shared

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/** Entry point for the iOS host app: `MainViewControllerKt.MainViewController()` in the exported `Shared` framework. */
fun MainViewController(): UIViewController = ComposeUIViewController(
    configure = { initKoin() },
) {
    App()
}
