package com.edmsplus.mobile.feature.tasks

import kotlin.test.Test
import kotlin.test.assertNotNull
import org.koin.dsl.koinApplication

class TasksModuleTest {
    @Test
    fun moduleLoadsIntoKoin() {
        val koin = koinApplication { modules(tasksModule) }
        assertNotNull(koin.koin)
        koin.close()
    }
}
