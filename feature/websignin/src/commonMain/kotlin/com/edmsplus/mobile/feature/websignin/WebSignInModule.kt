package com.edmsplus.mobile.feature.websignin

import com.edmsplus.mobile.feature.websignin.backup.BackupCodesViewModel
import com.edmsplus.mobile.feature.websignin.common.BackupCodeExporter
import com.edmsplus.mobile.feature.websignin.devices.DevicesViewModel
import com.edmsplus.mobile.feature.websignin.history.HistoryViewModel
import com.edmsplus.mobile.feature.websignin.offline.OfflineCodeViewModel
import com.edmsplus.mobile.feature.websignin.overview.OverviewViewModel
import com.edmsplus.mobile.feature.websignin.request.RequestViewModel
import com.edmsplus.mobile.feature.websignin.setup.SetupViewModel
import kotlin.time.Clock
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Koin bindings for feature:websignin. */
val webSignInModule = module {
    factory { BackupCodeExporter(clipboard = get(), sharer = get()) }
    viewModel { OverviewViewModel(repository = get(), biometric = get()) }
    viewModel { SetupViewModel(repository = get(), biometric = get(), exporter = get()) }
    viewModel { params -> RequestViewModel(requestId = params.get(), repository = get(), biometric = get(), clock = Clock.System) }
    viewModel { OfflineCodeViewModel(repository = get(), clipboard = get(), clock = Clock.System) }
    viewModel { DevicesViewModel(repository = get(), biometric = get()) }
    viewModel { HistoryViewModel(repository = get()) }
    viewModel { BackupCodesViewModel(repository = get(), biometric = get(), exporter = get()) }
}
