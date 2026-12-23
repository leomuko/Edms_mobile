package com.edmsplus.mobile.core.platform

import kotlin.coroutines.resume
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSError
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAErrorAppCancel
import platform.LocalAuthentication.LAErrorBiometryLockout
import platform.LocalAuthentication.LAErrorBiometryNotEnrolled
import platform.LocalAuthentication.LAErrorPasscodeNotSet
import platform.LocalAuthentication.LAErrorSystemCancel
import platform.LocalAuthentication.LAErrorUserCancel
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication

// Face ID needs NSFaceIDUsageDescription in the iOS app's Info.plist (added with the iOS app target).
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class IosBiometricAuthenticator : BiometricAuthenticator {
    override fun availability(): BiometricAvailability = memScoped {
        val error = alloc<ObjCObjectVar<NSError?>>()
        if (LAContext().canEvaluatePolicy(LAPolicyDeviceOwnerAuthentication, error.ptr)) {
            BiometricAvailability.Available
        } else {
            when (error.value?.code) {
                LAErrorBiometryNotEnrolled, LAErrorPasscodeNotSet -> BiometricAvailability.NotEnrolled
                else -> BiometricAvailability.NoHardware
            }
        }
    }

    override suspend fun authenticate(title: String, subtitle: String?): BiometricResult {
        val availability = availability()
        if (availability != BiometricAvailability.Available) return BiometricResult.Unavailable(availability)
        val context = LAContext()
        val reason = subtitle?.let { "$title. $it" } ?: title
        return suspendCancellableCoroutine { continuation ->
            context.evaluatePolicy(LAPolicyDeviceOwnerAuthentication, localizedReason = reason) { success, error ->
                val result = when {
                    success -> BiometricResult.Success
                    error?.code == LAErrorUserCancel || error?.code == LAErrorSystemCancel || error?.code == LAErrorAppCancel ->
                        BiometricResult.Cancelled
                    error?.code == LAErrorBiometryLockout -> BiometricResult.LockedOut
                    else -> BiometricResult.Failed(error?.localizedDescription)
                }
                if (continuation.isActive) continuation.resume(result)
            }
            continuation.invokeOnCancellation { context.invalidate() }
        }
    }
}
