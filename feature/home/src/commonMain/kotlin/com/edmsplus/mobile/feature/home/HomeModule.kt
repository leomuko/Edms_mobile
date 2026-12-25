package com.edmsplus.mobile.feature.home

import com.edmsplus.mobile.feature.home.home.HomeViewModel
import com.edmsplus.mobile.feature.home.needsaction.NeedsActionViewModel
import com.edmsplus.mobile.feature.home.notifications.NotificationsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Koin bindings for feature:home. */
val homeModule = module {
    viewModel { HomeViewModel(session = get(), home = get(), tasks = get(), documents = get(), notifications = get(), webSignIn = get()) }
    viewModel { NeedsActionViewModel(get()) }
    viewModel { NotificationsViewModel(get()) }
}
