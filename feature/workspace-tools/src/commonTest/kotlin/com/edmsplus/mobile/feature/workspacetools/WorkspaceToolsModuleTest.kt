package com.edmsplus.mobile.feature.workspacetools

import kotlin.test.Test
import kotlin.test.assertNotNull
import org.koin.dsl.koinApplication

class WorkspaceToolsModuleTest {
    @Test
    fun moduleLoadsIntoKoin() {
        val koin = koinApplication { modules(workspaceToolsModule) }
        assertNotNull(koin.koin)
        koin.close()
    }
}
