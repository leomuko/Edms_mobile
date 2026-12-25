package com.edmsplus.mobile.feature.auth

import kotlin.test.Test
import kotlin.test.assertNotNull
import org.koin.dsl.koinApplication

class AuthModuleTest {
    @Test
    fun moduleLoadsIntoKoin() {
        val koin = koinApplication { modules(authModule) }
        assertNotNull(koin.koin)
        koin.close()
    }
}
