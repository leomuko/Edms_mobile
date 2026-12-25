package com.edmsplus.mobile.feature.settings

import com.edmsplus.mobile.feature.settings.appearance.AppearanceViewModel
import com.edmsplus.mobile.feature.settings.applock.AppLockViewModel
import com.edmsplus.mobile.feature.settings.more.MoreViewModel
import com.edmsplus.mobile.feature.settings.notifications.NotificationsViewModel
import com.edmsplus.mobile.feature.settings.profile.ProfileViewModel
import com.edmsplus.mobile.feature.settings.signature.SignatureViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Koin bindings for feature:settings. */
val settingsModule = module {
    viewModel { MoreViewModel(session = get(), profile = get(), preferences = get(), webSignIn = get(), appInfo = get(), urlOpener = get()) }
    viewModel { ProfileViewModel(profiles = get()) }
    viewModel { SignatureViewModel(signatures = get(), results = get()) }
    viewModel { NotificationsViewModel(preferences = get()) }
    viewModel { AppearanceViewModel(preferences = get()) }
    viewModel { AppLockViewModel(preferences = get(), authenticator = get()) }
}
