package com.edmsplus.mobile.core.platform

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@Composable
actual fun rememberNotificationPermission(): NotificationPermission {
    val activity = LocalActivity.current
    val bridge = remember { ResultBridge<String, Boolean>() }
    val controller = remember(activity) { AndroidNotificationPermission(activity, bridge) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { bridge.deliver(it) }
    bridge.launch = { launcher.launch(it) }
    // The user may have changed it in system settings while the app was in the background.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { controller.refresh() }
    return controller
}

private class AndroidNotificationPermission(
    private val activity: Activity?,
    private val bridge: ResultBridge<String, Boolean>,
) : NotificationPermission {
    private val context: Context? = activity?.applicationContext
    private val prefs = context?.getSharedPreferences("edms_permissions", Context.MODE_PRIVATE)

    override var status by mutableStateOf(compute())
        private set

    fun refresh() {
        status = compute()
    }

    override suspend fun request(): NotificationPermissionStatus {
        val current = compute()
        status = current
        val canAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (current == NotificationPermissionStatus.NotAsked || current == NotificationPermissionStatus.Denied)
        if (!canAsk) return current
        bridge.request(Manifest.permission.POST_NOTIFICATIONS)
        // Android only answers "asked" once the dialog has been shown; used to tell "never asked" from "blocked".
        prefs?.edit()?.putBoolean(KEY_ASKED, true)?.apply()
        refresh()
        return status
    }

    override fun openSettings() {
        val host = activity ?: return
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, host.packageName)
        host.startActivity(intent)
    }

    private fun compute(): NotificationPermissionStatus {
        val host = activity ?: return NotificationPermissionStatus.Unavailable
        if (NotificationManagerCompat.from(host).areNotificationsEnabled()) return NotificationPermissionStatus.Granted
        // Before Android 13 there is no dialog; notifications are simply switched off in settings.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return NotificationPermissionStatus.Blocked
        val asked = prefs?.getBoolean(KEY_ASKED, false) ?: false
        return when {
            !asked -> NotificationPermissionStatus.NotAsked
            host.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) -> NotificationPermissionStatus.Denied
            else -> NotificationPermissionStatus.Blocked
        }
    }

    private companion object {
        const val KEY_ASKED = "notifications_asked"
    }
}
