package com.edmsplus.mobile.feature.websignin

import kotlin.test.Test
import kotlin.test.assertNotNull
import org.koin.dsl.koinApplication

class WebSignInModuleTest {
    @Test
    fun moduleLoadsIntoKoin() {
        val koin = koinApplication { modules(webSignInModule) }
        assertNotNull(koin.koin)
        koin.close()
    }
}
