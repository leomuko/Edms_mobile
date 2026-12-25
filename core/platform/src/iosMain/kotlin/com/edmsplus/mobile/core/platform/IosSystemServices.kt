package com.edmsplus.mobile.core.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.Foundation.NSBundle
import platform.Foundation.NSDate
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType
import platform.UIKit.UIPasteboard
import platform.UIKit.UIPasteboardOptionExpirationDate
import platform.UIKit.UIPasteboardOptionLocalOnly

internal class IosForegroundObserver : AppForegroundObserver {
    private val foreground = MutableStateFlow(true)
    override val isForeground: StateFlow<Boolean> = foreground.asStateFlow()

    init {
        val center = NSNotificationCenter.defaultCenter
        // Resign-active also fires for the app switcher and Face ID sheets; background entry is the lock trigger.
        center.addObserverForName(UIApplicationDidEnterBackgroundNotification, null, NSOperationQueue.mainQueue) { foreground.value = false }
        center.addObserverForName(UIApplicationDidBecomeActiveNotification, null, NSOperationQueue.mainQueue) { foreground.value = true }
    }
}

internal class IosClipboardService : ClipboardService {
    override val showsSystemConfirmation: Boolean = false

    override fun copy(text: String, sensitive: Boolean, label: String) {
        val board = UIPasteboard.generalPasteboard
        if (!sensitive) {
            board.string = text
            return
        }
        // Keep it off Universal Clipboard and let it expire.
        board.setItems(
            listOf(mapOf("public.utf8-plain-text" to text)),
            options = mapOf(
                UIPasteboardOptionLocalOnly to true,
                UIPasteboardOptionExpirationDate to NSDate.dateWithTimeIntervalSinceNow(60.0),
            ),
        )
    }
}

internal class IosUrlOpener : UrlOpener {
    override fun open(url: String): OpenUrlResult {
        if (!UrlPolicy.isAllowed(url)) return OpenUrlResult.Rejected
        val target = NSURL.URLWithString(url.trim()) ?: return OpenUrlResult.Rejected
        val application = UIApplication.sharedApplication
        if (!application.canOpenURL(target)) return OpenUrlResult.NoAppAvailable
        application.openURL(target, options = emptyMap<Any?, Any?>(), completionHandler = null)
        return OpenUrlResult.Opened
    }
}

internal class IosHaptics : Haptics {
    override fun confirm() = UINotificationFeedbackGenerator().notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeSuccess)
    override fun reject() = UINotificationFeedbackGenerator().notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeError)
    override fun select() = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleLight).impactOccurred()
}

internal class IosKeyValueStore : ObservableKeyValueStore() {
    private val defaults = NSUserDefaults.standardUserDefaults
    override fun readRaw(key: String): String? = defaults.stringForKey(key)
    override fun writeRaw(key: String, value: String) = defaults.setObject(value, forKey = key)
    override fun removeRaw(key: String) = defaults.removeObjectForKey(key)
}

// Keychain-backed store comes with the iOS screens; until then nothing is written, so no secret is stored unprotected.
internal class IosSecureStore : SecureStore {
    override fun get(key: String): String? = null
    override fun put(key: String, value: String): SecureWrite = SecureWrite.Failed
    override fun remove(key: String) = Unit
    override fun clear() = Unit
}

internal class IosSharer : Sharer {
    override suspend fun shareFile(bytes: ByteArray, fileName: String, mimeType: String): ShareResult = notYet()
    override suspend fun openInOtherApp(bytes: ByteArray, fileName: String, mimeType: String): ShareResult = notYet()
    override suspend fun saveToDownloads(bytes: ByteArray, fileName: String, mimeType: String): SaveResult =
        SaveResult.Failed("Not available on iOS yet")

    override fun shareText(text: String, subject: String?): ShareResult {
        val root = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return ShareResult.Failed("No visible screen")
        root.presentViewController(UIActivityViewController(listOf(text), null), animated = true, completion = null)
        return ShareResult.Launched
    }

    override suspend fun cleanUp() = Unit

    private fun notYet() = ShareResult.Failed("Not available on iOS yet")
}

internal fun iosAppInfo(): AppInfo {
    val info = NSBundle.mainBundle.infoDictionary
    return AppInfo(
        versionName = info?.get("CFBundleShortVersionString") as? String ?: "",
        versionCode = (info?.get("CFBundleVersion") as? String)?.toLongOrNull() ?: 0L,
        isDemo = false, // ASSUMPTION(build): the iOS target has no demo flavor yet; set from the iOS app when it gets one.
    )
}
