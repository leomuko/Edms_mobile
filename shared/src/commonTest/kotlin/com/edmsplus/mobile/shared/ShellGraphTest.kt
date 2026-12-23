package com.edmsplus.mobile.shared

import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.session.Session
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ShellGraphTest {
    @Test
    fun `each session state picks its graph`() {
        assertEquals(ShellGraph.SignedOut, Session.SignedOut.toShellGraph())
        assertEquals(ShellGraph.NeedsWorkspace, Session.NeedsWorkspace(testUser).toShellGraph())
        assertEquals(ShellGraph.Active(WorkspaceId(104)), activeIn(104).toShellGraph())
    }

    @Test
    fun `the same workspace keeps the same graph and another workspace starts a new one`() {
        assertEquals(activeIn(104).toShellGraph(), activeIn(104).toShellGraph())
        assertNotEquals(activeIn(104).toShellGraph(), activeIn(212).toShellGraph())
    }

    @Test
    fun `signing out and in again is a new graph each way`() {
        val graphs = listOf(Session.SignedOut, Session.NeedsWorkspace(testUser), activeIn(104)).map { it.toShellGraph() }
        assertEquals(3, graphs.toSet().size)
    }
}
