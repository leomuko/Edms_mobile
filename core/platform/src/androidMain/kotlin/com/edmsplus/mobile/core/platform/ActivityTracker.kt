package com.edmsplus.mobile.core.platform

import android.app.Activity
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks the resumed Activity (weakly, so nothing leaks) and whether any Activity is started.
 * Services that need a window (biometric prompt, haptics, starting intents) use [current].
 * Created at app start so it sees the first Activity.
 */
internal class ActivityTracker(private val application: Application) :
    Application.ActivityLifecycleCallbacks, AppForegroundObserver {

    private var currentRef: WeakReference<Activity>? = null
    private var startedCount = 0
    private val foreground = MutableStateFlow(false)

    override val isForeground: StateFlow<Boolean> = foreground.asStateFlow()

    val current: Activity? get() = currentRef?.get()

    init {
        application.registerActivityLifecycleCallbacks(this)
    }

    /** Starts [intent] from the visible Activity, or from the application context when there is none. False if no app can handle it. */
    fun start(intent: Intent): Boolean {
        val host = current
        return try {
            if (host != null) {
                host.startActivity(intent)
            } else {
                application.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    override fun onActivityStarted(activity: Activity) {
        startedCount++
        foreground.value = true
    }

    override fun onActivityStopped(activity: Activity) {
        // A configuration change restarts the Activity; that is not leaving the app.
        if (activity.isChangingConfigurations) {
            startedCount = (startedCount - 1).coerceAtLeast(0)
            return
        }
        startedCount = (startedCount - 1).coerceAtLeast(0)
        if (startedCount == 0) foreground.value = false
    }

    override fun onActivityResumed(activity: Activity) {
        currentRef = WeakReference(activity)
    }

    override fun onActivityPaused(activity: Activity) = clear(activity)
    override fun onActivityDestroyed(activity: Activity) = clear(activity)
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    private fun clear(activity: Activity) {
        if (current === activity) currentRef = null
    }
}
