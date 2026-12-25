package com.edmsplus.mobile.core.platform

import app.cash.turbine.test
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class StoresTest {
    private enum class Mode { A, B }

    @Test fun typedAccessorsFallBackToDefaults() {
        val store = InMemoryKeyValueStore()
        assertFalse(store.getBoolean("x"))
        assertEquals(Mode.B, store.getEnum("m", Mode.B))
        store.put("m", "GONE")
        assertEquals(Mode.B, store.getEnum("m", Mode.B))
        store.putEnum("m", Mode.A)
        assertEquals(Mode.A, store.getEnum("m", Mode.B))
        store.putBoolean("x", true)
        assertTrue(store.getBoolean("x"))
        store.putInt("n", 7)
        assertEquals(7, store.getInt("n"))
    }

    @Test fun observeEmitsCurrentThenChangesForThatKeyOnly() = runTest {
        val store = InMemoryKeyValueStore()
        store.observe("a").test {
            assertNull(awaitItem())
            store.put("b", "ignored")
            store.put("a", "1")
            assertEquals("1", awaitItem())
            store.put("a", "1")
            store.remove("a")
            assertNull(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun urlPolicyAllowsOnlyWebMailAndPhone() {
        assertTrue(UrlPolicy.isAllowed("https://example.com"))
        assertTrue(UrlPolicy.isAllowed("MAILTO:a@example.com"))
        assertFalse(UrlPolicy.isAllowed("javascript:alert(1)"))
        assertFalse(UrlPolicy.isAllowed("file:///etc/hosts"))
        assertFalse(UrlPolicy.isAllowed("https:"))
        assertFalse(UrlPolicy.isAllowed("example.com"))
    }
}
