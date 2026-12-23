package com.edmsplus.mobile.shared

import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.session.Session

/**
 * Which navigation graph the shell shows. Derived from `SessionRepository.session`; two values are equal
 * only when they must share one set of back stacks and view models, so a change of workspace is a
 * different graph and everything below it starts fresh.
 */
internal sealed interface ShellGraph {
    data object SignedOut : ShellGraph

    data object NeedsWorkspace : ShellGraph

    data class Active(val workspaceId: WorkspaceId) : ShellGraph
}

internal fun Session.toShellGraph(): ShellGraph = when (this) {
    Session.SignedOut -> ShellGraph.SignedOut
    is Session.NeedsWorkspace -> ShellGraph.NeedsWorkspace
    is Session.Active -> ShellGraph.Active(workspace.id)
}
