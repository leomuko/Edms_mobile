package com.edmsplus.mobile.feature.auth

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.AppLock
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.CheckEmail
import com.edmsplus.mobile.core.navigation.ForgotPassword
import com.edmsplus.mobile.core.navigation.Register
import com.edmsplus.mobile.core.navigation.SelectWorkspace
import com.edmsplus.mobile.core.navigation.SignIn
import com.edmsplus.mobile.feature.auth.checkemail.CheckEmailRoute
import com.edmsplus.mobile.feature.auth.forgot.ForgotPasswordRoute
import com.edmsplus.mobile.feature.auth.lock.AppLockRoute
import com.edmsplus.mobile.feature.auth.register.RegisterRoute
import com.edmsplus.mobile.feature.auth.signin.SignInRoute
import com.edmsplus.mobile.feature.auth.workspace.SelectWorkspaceRoute

/** Navigation entries owned by feature:auth (sign-in, registration, password reset and workspace selection). */
fun EntryProviderScope<NavKey>.authEntries(navigator: AppNavigator) {
    entry<SignIn> { SignInRoute(navigator) }
    entry<Register> { RegisterRoute(navigator) }
    entry<ForgotPassword> { ForgotPasswordRoute(navigator) }
    entry<CheckEmail> { key -> CheckEmailRoute(key.email, key.reason, navigator) }
    entry<AppLock> { AppLockRoute() }
    entry<SelectWorkspace> { key -> SelectWorkspaceRoute(key.fromSettings, navigator) }
}
