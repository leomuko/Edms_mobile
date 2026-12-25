package com.edmsplus.mobile.shared

import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.session.WorkspaceRole

internal val testUser = Person(UserNo(1), "Test User", "test@example.com", "Tester", "Ops", DepartmentId(1), 1)

internal fun activeIn(id: Long) = Session.Active(testUser, Workspace(WorkspaceId(id), "Workspace $id", WorkspaceRole.NORMAL, 3))
