package com.edmsplus.mobile.core.platform

import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Koin bindings for every platform service. Services that need an Activity result (file picker,
 * scanners, notification permission) are not bound here: obtain them in Compose with `rememberXxx()`.
 */
val platformModule: Module = module { includes(platformServicesModule()) }

/** The per-platform bindings: biometrics, sharer, clipboard, stores, haptics, foreground observer, app info... */
internal expect fun platformServicesModule(): Module
