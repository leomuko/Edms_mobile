package com.edmsplus.mobile

import com.edmsplus.mobile.core.datafake.fakeDataModule
import com.edmsplus.mobile.core.navigation.EntryContributor
import com.edmsplus.mobile.feature.demo.demoEntries
import com.edmsplus.mobile.feature.demo.demoModule
import org.koin.core.module.Module

/** Demo flavor: in-memory data and the demo controls. The `prod` flavor will supply its own copy of this file. */
internal fun flavorModules(): List<Module> = listOf(fakeDataModule, demoModule)

internal fun flavorEntries(): List<EntryContributor> = listOf { navigator -> demoEntries(navigator) }
