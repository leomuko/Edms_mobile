package com.edmsplus.mobile.feature.messages

import kotlin.test.Test
import kotlin.test.assertNotNull
import org.koin.dsl.koinApplication

class MessagesModuleTest {
    @Test
    fun moduleLoadsIntoKoin() {
        val koin = koinApplication { modules(messagesModule) }
        assertNotNull(koin.koin)
        koin.close()
    }
}
