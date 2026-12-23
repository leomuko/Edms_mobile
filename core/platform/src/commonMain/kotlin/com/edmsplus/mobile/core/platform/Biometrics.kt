package com.edmsplus.mobile.core.platform

enum class BiometricAvailability {
    /** A biometric or the device PIN/pattern/password can be used. */
    Available,
    /** Hardware exists but nothing is enrolled and no device credential is set. */
    NotEnrolled,
    /** No biometric hardware and no secure lock screen support, or the platform can't tell. */
    NoHardware,
}

sealed interface BiometricResult {
    data object Success : BiometricResult
    /** The user dismissed the prompt. */
    data object Cancelled : BiometricResult
    /** Too many wrong attempts; the system blocks the prompt for a while. */
    data object LockedOut : BiometricResult
    data class Unavailable(val reason: BiometricAvailability) : BiometricResult
    data class Failed(val message: String?) : BiometricResult
}

/** Biometric prompt that falls back to the device credential. Never stores or sees biometric data. */
interface BiometricAuthenticator {
    fun availability(): BiometricAvailability
    suspend fun authenticate(title: String, subtitle: String? = null): BiometricResult
}
