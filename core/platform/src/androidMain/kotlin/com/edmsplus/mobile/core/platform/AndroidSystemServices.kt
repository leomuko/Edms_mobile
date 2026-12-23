package com.edmsplus.mobile.core.platform

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.PersistableBundle
import android.view.HapticFeedbackConstants
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.net.toUri
import java.util.WeakHashMap

internal class AndroidClipboardService(context: Context) : ClipboardService {
    private val clipboard = context.getSystemService(ClipboardManager::class.java)

    override val showsSystemConfirmation: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    override fun copy(text: String, sensitive: Boolean, label: String) {
        val clip = ClipData.newPlainText(label, text)
        if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        }
        clipboard.setPrimaryClip(clip)
    }
}

internal class AndroidUrlOpener(private val tracker: ActivityTracker) : UrlOpener {
    override fun open(url: String): OpenUrlResult {
        if (!UrlPolicy.isAllowed(url)) return OpenUrlResult.Rejected
        val intent = Intent(Intent.ACTION_VIEW, url.trim().toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
        return if (tracker.start(intent)) OpenUrlResult.Opened else OpenUrlResult.NoAppAvailable
    }
}

internal class AndroidHaptics(private val tracker: ActivityTracker) : Haptics {
    private val sdk = Build.VERSION.SDK_INT

    override fun confirm() = perform(if (sdk >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    override fun reject() = perform(if (sdk >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
    override fun select() = perform(HapticFeedbackConstants.CLOCK_TICK)

    // Uses the view so the system's touch-feedback setting is respected and no VIBRATE permission is needed.
    private fun perform(constant: Int) {
        tracker.current?.window?.decorView?.performHapticFeedback(constant)
    }
}

internal class AndroidKeyValueStore(context: Context) : ObservableKeyValueStore() {
    private val prefs: SharedPreferences = context.getSharedPreferences("edms_prefs", Context.MODE_PRIVATE)
    override fun readRaw(key: String): String? = prefs.getString(key, null)
    override fun writeRaw(key: String, value: String) = prefs.edit().putString(key, value).apply()
    override fun removeRaw(key: String) = prefs.edit().remove(key).apply()
}

internal fun appInfoOf(context: Context): AppInfo {
    val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
    return AppInfo(
        versionName = info.versionName.orEmpty(),
        versionCode = PackageInfoCompat.getLongVersionCode(info),
        // ASSUMPTION(build): the demo flavor is the one whose applicationIdSuffix is ".demo" (androidApp/build.gradle.kts).
        isDemo = context.packageName.endsWith(".demo"),
    )
}

/** Counts holders per window so two overlapping secure screens don't clear each other's flag. Main thread only. */
private object SecureWindows {
    private val holders = WeakHashMap<Window, Int>()

    fun acquire(window: Window) {
        val count = holders[window] ?: 0
        holders[window] = count + 1
        if (count == 0) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    fun release(window: Window) {
        val count = (holders[window] ?: return) - 1
        if (count <= 0) {
            holders.remove(window)
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            holders[window] = count
        }
    }
}

@Composable
actual fun SecureScreen(enabled: Boolean) {
    val window = LocalActivity.current?.window
    DisposableEffect(window, enabled) {
        if (enabled && window != null) {
            SecureWindows.acquire(window)
            onDispose { SecureWindows.release(window) }
        } else {
            onDispose { }
        }
    }
}
