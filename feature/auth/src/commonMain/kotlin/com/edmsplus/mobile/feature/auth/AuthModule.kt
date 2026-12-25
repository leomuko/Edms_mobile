package com.edmsplus.mobile.feature.auth

import com.edmsplus.mobile.core.navigation.CheckEmailReason
import com.edmsplus.mobile.feature.auth.checkemail.CheckEmailViewModel
import com.edmsplus.mobile.feature.auth.forgot.ForgotPasswordViewModel
import com.edmsplus.mobile.feature.auth.lock.AppLockViewModel
import com.edmsplus.mobile.feature.auth.register.RegisterViewModel
import com.edmsplus.mobile.feature.auth.signin.SignInViewModel
import com.edmsplus.mobile.feature.auth.workspace.SelectWorkspaceViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Koin bindings for feature:auth. */
val authModule = module {
    viewModel { SignInViewModel(get()) }
    viewModel { RegisterViewModel(get()) }
    viewModel { ForgotPasswordViewModel(get()) }
    viewModel { (email: String, reason: CheckEmailReason) -> CheckEmailViewModel(email, reason, get()) }
    viewModel { (promptTitle: String) -> AppLockViewModel(promptTitle, get(), get(), get()) }
    viewModel { (fromSettings: Boolean) -> SelectWorkspaceViewModel(fromSettings, get(), get()) }
}
