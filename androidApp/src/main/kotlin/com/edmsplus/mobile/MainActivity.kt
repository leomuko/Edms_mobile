package com.edmsplus.mobile

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.edmsplus.mobile.shared.App

// FragmentActivity rather than ComponentActivity: BiometricPrompt needs it.
class MainActivity : FragmentActivity() {
    /** The theme the app shows, which Appearance can set apart from the system's. Null until the first frame. */
    private var appInDarkTheme: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        applySystemBars()
        setContent {
            App(
                extraEntries = flavorEntries(),
                onDarkThemeResolved = { dark ->
                    appInDarkTheme = dark
                    applySystemBars()
                },
            )
        }
    }

    // The activity handles uiMode itself, and the system resets the bar icons when it goes dark or light.
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applySystemBars()
    }

    /** Edge to edge, with bar icons that contrast with the app's theme rather than the system's. */
    private fun applySystemBars() {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { resources ->
            appInDarkTheme ?: resources.configuration.isNight
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    private val Configuration.isNight: Boolean
        get() = uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
}
