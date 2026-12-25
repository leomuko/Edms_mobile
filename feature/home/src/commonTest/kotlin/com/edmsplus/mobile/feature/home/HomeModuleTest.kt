package com.edmsplus.mobile.feature.home

import kotlin.test.Test
import kotlin.test.assertNotNull
import org.koin.dsl.koinApplication

class HomeModuleTest {
    @Test
    fun moduleLoadsIntoKoin() {
        val koin = koinApplication { modules(homeModule) }
        assertNotNull(koin.koin)
        koin.close()
    }
}
