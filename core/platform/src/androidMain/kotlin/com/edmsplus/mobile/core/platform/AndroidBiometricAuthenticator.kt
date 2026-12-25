package com.edmsplus.mobile.core.platform

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

// WEAK | DEVICE_CREDENTIAL is the strongest combination supported from API 26 (STRONG | CREDENTIAL fails on 28-29).
private const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

internal class AndroidBiometricAuthenticator(
    private val context: Context,
    private val tracker: ActivityTracker,
) : BiometricAuthenticator {

    override fun availability(): BiometricAvailability =
        when (BiometricManager.from(context).canAuthenticate(AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.Available
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NotEnrolled
            else -> BiometricAvailability.NoHardware
        }

    override suspend fun authenticate(title: String, subtitle: String?): BiometricResult {
        val availability = availability()
        if (availability != BiometricAvailability.Available) return BiometricResult.Unavailable(availability)
        val activity = tracker.current as? FragmentActivity
            ?: return BiometricResult.Failed("No visible screen to show the prompt on")

        return suspendCancellableCoroutine { continuation ->
            val executor = ContextCompat.getMainExecutor(activity)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) =
                    finish(BiometricResult.Success)

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) =
                    finish(errorCode.toResult(errString.toString()))

                // onAuthenticationFailed means "wrong finger, try again": the prompt stays open.
                private fun finish(result: BiometricResult) {
                    if (continuation.isActive) continuation.resume(result)
                }
            }
            val prompt = BiometricPrompt(activity, executor, callback)
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .apply { subtitle?.let(::setSubtitle) }
                .setAllowedAuthenticators(AUTHENTICATORS)
                .setConfirmationRequired(false)
                .build()
            prompt.authenticate(info)
            continuation.invokeOnCancellation { executor.execute { prompt.cancelAuthentication() } }
        }
    }

    private fun Int.toResult(message: String): BiometricResult = when (this) {
        BiometricPrompt.ERROR_USER_CANCELED,
        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
        BiometricPrompt.ERROR_CANCELED -> BiometricResult.Cancelled
        BiometricPrompt.ERROR_LOCKOUT,
        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> BiometricResult.LockedOut
        BiometricPrompt.ERROR_NO_BIOMETRICS,
        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> BiometricResult.Unavailable(BiometricAvailability.NotEnrolled)
        BiometricPrompt.ERROR_HW_NOT_PRESENT,
        BiometricPrompt.ERROR_HW_UNAVAILABLE -> BiometricResult.Unavailable(BiometricAvailability.NoHardware)
        else -> BiometricResult.Failed(message)
    }
}
