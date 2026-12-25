package com.edmsplus.mobile.feature.planner

import kotlin.test.Test
import kotlin.test.assertNotNull
import org.koin.dsl.koinApplication

class PlannerModuleTest {
    @Test
    fun moduleLoadsIntoKoin() {
        val koin = koinApplication { modules(plannerModule) }
        assertNotNull(koin.koin)
        koin.close()
    }
}
