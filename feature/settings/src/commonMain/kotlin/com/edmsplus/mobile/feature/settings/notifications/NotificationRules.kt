package com.edmsplus.mobile.feature.settings.notifications

import com.edmsplus.mobile.core.domain.profile.NotificationCategory
import com.edmsplus.mobile.core.domain.profile.NotificationPreferences
import com.edmsplus.mobile.core.domain.profile.QuietHours
import com.edmsplus.mobile.core.platform.NotificationPermissionStatus
import kotlinx.datetime.LocalTime

/** What flipping the push switch should do, given what the system allows. */
sealed interface PushDecision {
    /** Store the new value. */
    data class Apply(val enabled: Boolean) : PushDecision

    /** Ask the system for permission first, then store "on" if it is granted. */
    data object RequestPermission : PushDecision

    /** The system will not ask again; the only way is the system settings. */
    data object OpenSystemSettings : PushDecision
}

object NotificationRules {
    /** Turning off never needs the system; turning on needs permission. */
    fun pushDecision(status: NotificationPermissionStatus, turnOn: Boolean): PushDecision = when {
        !turnOn -> PushDecision.Apply(false)
        status == NotificationPermissionStatus.Granted || status == NotificationPermissionStatus.Unavailable -> PushDecision.Apply(true)
        status == NotificationPermissionStatus.Blocked -> PushDecision.OpenSystemSettings
        else -> PushDecision.RequestPermission
    }

    /** Push is really on only when the user wants it and the system lets the app show it. */
    fun pushActive(prefs: NotificationPreferences, status: NotificationPermissionStatus): Boolean =
        prefs.pushEnabled && status.allowsPush()

    /** A type counts as on only while push itself is active. */
    fun categoryActive(prefs: NotificationPreferences, status: NotificationPermissionStatus, category: NotificationCategory): Boolean =
        pushActive(prefs, status) && prefs.categories[category] == true

    /** The user turned push on but the system has it blocked, so the screen explains and offers system settings. */
    fun needsSystemSettings(prefs: NotificationPreferences, status: NotificationPermissionStatus): Boolean =
        status == NotificationPermissionStatus.Blocked || (prefs.pushEnabled && status == NotificationPermissionStatus.Denied)

    /** Quiet hours need two different times; equal times would mean "silent all day" or "never", which is unclear. */
    fun isValidQuietHours(start: LocalTime, end: LocalTime): Boolean = start != end

    /** 22:00 to 07:00 runs past midnight. */
    fun runsOvernight(hours: QuietHours): Boolean = hours.start > hours.end

    /** Times offered in the quiet hours pickers, every half hour. */
    val QuietTimeOptions: List<LocalTime> = (0 until 48).map { LocalTime(it / 2, if (it % 2 == 0) 0 else 30) }

    fun format(time: LocalTime): String = "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"

    val Categories = listOf(
        NotificationCategory.APPROVALS,
        NotificationCategory.MEMOS,
        NotificationCategory.LETTERS_AND_CIRCULARS,
        NotificationCategory.TASKS,
        NotificationCategory.MENTIONS,
    )

    private fun NotificationPermissionStatus.allowsPush() =
        this == NotificationPermissionStatus.Granted || this == NotificationPermissionStatus.Unavailable
}
