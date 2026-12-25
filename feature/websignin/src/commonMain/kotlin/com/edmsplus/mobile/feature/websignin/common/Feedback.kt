package com.edmsplus.mobile.feature.websignin.common

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.websignin.resources.Res
import com.edmsplus.mobile.feature.websignin.resources.websignin_msg_biometric_failed
import com.edmsplus.mobile.feature.websignin.resources.websignin_msg_cancelled
import com.edmsplus.mobile.feature.websignin.resources.websignin_msg_copied
import com.edmsplus.mobile.feature.websignin.resources.websignin_msg_device_removed
import com.edmsplus.mobile.feature.websignin.resources.websignin_msg_locked_out
import com.edmsplus.mobile.feature.websignin.resources.websignin_msg_no_screen_lock
import com.edmsplus.mobile.feature.websignin.resources.websignin_msg_save_failed
import com.edmsplus.mobile.feature.websignin.resources.websignin_msg_saved
import com.edmsplus.mobile.feature.websignin.resources.websignin_msg_turned_off
import org.jetbrains.compose.resources.getString

/** One-line confirmations and failures shown in a snackbar. */
internal sealed interface Feedback {
    data object TurnedOff : Feedback
    data object DeviceRemoved : Feedback
    data object Copied : Feedback
    data object Saved : Feedback
    data object SaveFailed : Feedback
    data object Cancelled : Feedback
    data object NoScreenLock : Feedback
    data object LockedOut : Feedback
    data object BiometricFailed : Feedback
    data class Failed(val error: DataError) : Feedback
}

internal fun Confirmation.toFeedback(): Feedback = when (this) {
    Confirmation.Confirmed -> error("Confirmed is not a failure")
    Confirmation.Cancelled -> Feedback.Cancelled
    Confirmation.LockedOut -> Feedback.LockedOut
    Confirmation.NoScreenLock -> Feedback.NoScreenLock
    Confirmation.Failed -> Feedback.BiometricFailed
}

internal suspend fun Feedback.message(): String = when (this) {
    Feedback.TurnedOff -> getString(Res.string.websignin_msg_turned_off)
    Feedback.DeviceRemoved -> getString(Res.string.websignin_msg_device_removed)
    Feedback.Copied -> getString(Res.string.websignin_msg_copied)
    Feedback.Saved -> getString(Res.string.websignin_msg_saved)
    Feedback.SaveFailed -> getString(Res.string.websignin_msg_save_failed)
    Feedback.Cancelled -> getString(Res.string.websignin_msg_cancelled)
    Feedback.NoScreenLock -> getString(Res.string.websignin_msg_no_screen_lock)
    Feedback.LockedOut -> getString(Res.string.websignin_msg_locked_out)
    Feedback.BiometricFailed -> getString(Res.string.websignin_msg_biometric_failed)
    is Feedback.Failed -> getString(error.messageRes)
}
