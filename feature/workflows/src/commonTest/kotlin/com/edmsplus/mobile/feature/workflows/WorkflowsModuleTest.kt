package com.edmsplus.mobile.feature.workflows

import kotlin.test.Test
import kotlin.test.assertNotNull
import org.koin.dsl.koinApplication

class WorkflowsModuleTest {
    @Test
    fun moduleLoadsIntoKoin() {
        val koin = koinApplication { modules(workflowsModule) }
        assertNotNull(koin.koin)
        koin.close()
    }
}
