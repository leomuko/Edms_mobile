package com.edmsplus.mobile.feature.demo

import com.edmsplus.mobile.feature.demo.controls.DemoControlsViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Koin bindings for feature:demo. Needs a `DemoController`, which core:data-fake binds. */
val demoModule = module {
    viewModelOf(::DemoControlsViewModel)
}
