package com.edmsplus.mobile.feature.settings

import kotlin.test.Test
import kotlin.test.assertNotNull
import org.koin.dsl.koinApplication

class SettingsModuleTest {
    @Test
    fun moduleLoadsIntoKoin() {
        val koin = koinApplication { modules(settingsModule) }
        assertNotNull(koin.koin)
        koin.close()
    }
}
