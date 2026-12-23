package com.edmsplus.mobile.core.navigation

import kotlinx.serialization.Serializable

/** feature:auth. SignIn, Register, ForgotPassword and CheckEmail form the signed-out graph. */
@Serializable
data object SignIn : EdmsKey

@Serializable
data object Register : EdmsKey

@Serializable
data object ForgotPassword : EdmsKey

/** "Check your email" confirmation after [Register] or [ForgotPassword]. */
@Serializable
data class CheckEmail(val email: String, val reason: CheckEmailReason) : EdmsKey

@Serializable
enum class CheckEmailReason { Registration, PasswordReset }

/**
 * Organizations, Invitations, My requests, Join. [fromSettings] is true when opened from More to
 * switch workspace: it then shows a back button and marks the current workspace.
 */
@Serializable
data class SelectWorkspace(val fromSettings: Boolean = false) : EdmsKey

/** Biometric unlock shown on cold start and after the app was in the background. */
@Serializable
data object AppLock : EdmsKey
