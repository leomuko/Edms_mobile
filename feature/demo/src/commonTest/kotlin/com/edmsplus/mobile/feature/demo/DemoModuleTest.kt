package com.edmsplus.mobile.feature.demo

import kotlin.test.Test
import kotlin.test.assertNotNull
import org.koin.dsl.koinApplication

class DemoModuleTest {
    @Test
    fun moduleLoadsIntoKoin() {
        val koin = koinApplication { modules(demoModule) }
        assertNotNull(koin.koin)
        koin.close()
    }
}
