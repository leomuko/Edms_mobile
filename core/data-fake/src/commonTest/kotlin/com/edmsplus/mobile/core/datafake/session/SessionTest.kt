package com.edmsplus.mobile.core.datafake.session

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.error
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.InvitationId
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.session.JoinRequestStatus
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.WorkspaceRole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class SessionTest {
    @Test
    fun `password wrong is rejected as Unauthorized and the user stays signed out`() = runTest {
        val env = Env(this, backgroundScope, workspace = null)
        assertEquals(DataError.Unauthorized, env.session.signIn("amara.okello@example.com", "wrong", true).error())
        assertEquals(Session.SignedOut, env.session.session.value)
    }

    @Test
    fun `malformed e-mail and empty password are field validation errors`() = runTest {
        val env = Env(this, backgroundScope, workspace = null)
        val error = env.session.signIn("not-an-email", "", false).error()
        assertIs<DataError.Validation>(error)
        assertEquals(setOf("email", "password"), error.fields.keys)
    }

    @Test
    fun `sign in then choose a workspace activates it`() = runTest {
        val env = Env(this, backgroundScope, workspace = null)
        env.session.signIn("amara.okello@example.com", "anything", true).value()
        assertIs<Session.NeedsWorkspace>(env.session.session.value)
        env.session.selectWorkspace(WorkspaceId(104)).value()
        val active = env.session.session.value
        assertIs<Session.Active>(active)
        assertEquals("Northwind Holdings", active.workspace.name)
        assertEquals("Amara Okello", active.user.name)
    }

    @Test
    fun `selecting an unknown workspace is NotFound and signing out clears the session`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(DataError.NotFound, env.session.switchWorkspace(WorkspaceId(999)).error())
        env.session.signOut()
        assertEquals(Session.SignedOut, env.session.session.value)
    }

    @Test
    fun `switching workspace switches every data source`() = runTest {
        val env = Env(this, backgroundScope)
        val northwindFolders = env.documents.folder(FolderId.Root).content().folderCount
        val northwindWorkflows = env.workflows.workflows(com.edmsplus.mobile.core.domain.workflows.WorkflowScope.ALL_INVOLVED).content().items.size
        env.session.switchWorkspace(WorkspaceId(212)).value()
        assertEquals(2, env.documents.folder(FolderId.Root).content().folderCount)
        assertTrue(northwindFolders > 2)
        assertEquals(1, env.workflows.workflows(com.edmsplus.mobile.core.domain.workflows.WorkflowScope.ALL_INVOLVED).content().items.size)
        assertTrue(northwindWorkflows > 10)
        assertTrue(env.letters.letters(com.edmsplus.mobile.core.domain.communications.LetterFilter.IN_TRAY).content().isEmpty())
        assertTrue(env.recycleBin.items().content().isEmpty())
        assertTrue(env.teams.teams().content().isEmpty())
    }

    @Test
    fun `accepting an invitation adds the workspace and removes the invitation`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(2, env.workspaces.invitations().content().size)
        val workspace = env.workspaces.acceptInvitation(InvitationId("inv-harbor")).value()
        assertEquals("Harbor Logistics", workspace.name)
        assertTrue(env.workspaces.workspaces().content().any { it.id == WorkspaceId(330) })
        assertEquals(1, env.workspaces.invitations().content().size)
        env.session.switchWorkspace(WorkspaceId(330)).value()
        assertEquals(0, env.documents.folder(FolderId.Root).content().folderCount)
    }

    @Test
    fun `declining removes the invitation and a second decline is NotFound`() = runTest {
        val env = Env(this, backgroundScope)
        env.workspaces.declineInvitation(InvitationId("inv-pinewood")).value()
        assertEquals(DataError.NotFound, env.workspaces.declineInvitation(InvitationId("inv-pinewood")).error())
    }

    @Test
    fun `join requests validate the organization and can be cancelled`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(DataError.NotFound, env.workspaces.requestToJoin(WorkspaceId(1), "hi").error())
        assertEquals(DataError.Conflict, env.workspaces.requestToJoin(WorkspaceId(104), "hi").error())
        val request = env.workspaces.requestToJoin(WorkspaceId(418), "Please add me").value()
        assertEquals(JoinRequestStatus.PENDING, request.status)
        assertEquals(DataError.Conflict, env.workspaces.requestToJoin(WorkspaceId(418), "again").error())
        env.workspaces.cancelRequest(request.id).value()
        assertEquals(JoinRequestStatus.CANCELLED, env.workspaces.joinRequests().content().first { it.id == request.id }.status)
        assertEquals(DataError.Conflict, env.workspaces.cancelRequest(request.id).error())
    }

    @Test
    fun `creating an organization makes the user its admin`() = runTest {
        val env = Env(this, backgroundScope)
        assertIs<DataError.Validation>(env.workspaces.createOrganization("A").error())
        val workspace = env.workspaces.createOrganization("  Harvest Co  ").value()
        assertEquals("Harvest Co", workspace.name)
        assertEquals(WorkspaceRole.ADMIN, workspace.role)
        assertEquals(3, env.workspaces.workspaces().content().size)
    }

    @Test
    fun `registration checks name e-mail and the password rules`() = runTest {
        val env = Env(this, backgroundScope, workspace = null)
        val error = env.session.register("", "bad", "short").error()
        assertIs<DataError.Validation>(error)
        assertEquals(setOf("name", "email", "password"), error.fields.keys)
        env.session.register("Test Person", "test.person@example.com", "abcdef12").value()
    }

    @Test
    fun `password reset never reveals whether the account exists`() = runTest {
        val env = Env(this, backgroundScope, workspace = null)
        env.session.requestPasswordReset("nobody.at.all@example.com").value()
        assertIs<DataError.Validation>(env.session.requestPasswordReset("nope").error())
    }
}
