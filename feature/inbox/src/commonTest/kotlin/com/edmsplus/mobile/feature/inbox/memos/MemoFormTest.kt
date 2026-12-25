package com.edmsplus.mobile.feature.inbox.memos

import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.DraftId
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.feature.inbox.memos.compose.Directory
import com.edmsplus.mobile.feature.inbox.memos.compose.MemoField
import com.edmsplus.mobile.feature.inbox.memos.compose.MemoFieldError
import com.edmsplus.mobile.feature.inbox.memos.compose.MemoForm
import com.edmsplus.mobile.feature.inbox.memos.compose.firstField
import com.edmsplus.mobile.feature.inbox.testing.Daniel
import com.edmsplus.mobile.feature.inbox.testing.Departments
import com.edmsplus.mobile.feature.inbox.testing.Everyone
import com.edmsplus.mobile.feature.inbox.testing.Grace
import com.edmsplus.mobile.feature.inbox.testing.Roles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MemoFormTest {
    private val directory = Directory(Everyone, Departments, Roles)

    @Test
    fun departmentShortcutsListTheirMembersAndSkipEmptyDepartments() {
        val groups = directory.groups.associateBy { it.id }
        assertEquals(setOf("2", "3"), groups.getValue("department:1").memberIds)
        assertEquals(setOf("4"), groups.getValue("department:2").memberIds)
        assertTrue("department:9" !in groups, "a department nobody belongs to is not offered")
    }

    @Test
    fun roleShortcutsCoverThePeopleHoldingTheRoleAndSkipUnfilledRoles() {
        val groups = directory.groups.associateBy { it.id }
        assertEquals("Head of Finance", groups.getValue("role:1").label)
        assertEquals(setOf("2"), groups.getValue("role:1").memberIds)
        assertTrue("role:2" !in groups, "nobody is Head of Legal")
    }

    @Test
    fun aBlankFormHasThreeErrorsInFormOrder() {
        val errors = MemoForm().validate()
        assertEquals(listOf(MemoField.To, MemoField.Subject, MemoField.Message), errors.keys.toList())
        assertEquals(MemoField.To, errors.firstField())
    }

    @Test
    fun whitespaceOnlyTextCountsAsEmpty() {
        val form = MemoForm(to = listOf(Daniel), subject = "   ", message = "\n")
        assertEquals(setOf(MemoField.Subject, MemoField.Message), form.validate().keys)
    }

    @Test
    fun hoursAreOnlyCheckedWhenAResponseIsAsked() {
        val ask = MemoForm(to = listOf(Daniel), subject = "s", message = "m", requiredResponse = RequiredResponse.FEEDBACK)
        assertEquals(MemoFieldError.HoursInvalid, ask.validate()[MemoField.RespondWithin])
        assertEquals(MemoFieldError.HoursInvalid, ask.copy(respondWithinHours = "721").validate()[MemoField.RespondWithin])
        assertNull(ask.copy(respondWithinHours = "1").validate()[MemoField.RespondWithin])
        assertNull(ask.copy(requiredResponse = RequiredResponse.READ).validate()[MemoField.RespondWithin])
    }

    @Test
    fun theDraftKeepsTheFormExactly() {
        val draft = MemoForm(to = listOf(Daniel), cc = listOf(Grace), subject = "S", message = "M", requiredResponse = RequiredResponse.ACKNOWLEDGE, respondWithinHours = " 6 ")
            .toDraft(DraftId("d"))
        assertEquals(listOf(Daniel.userNo), draft.toPeople)
        assertEquals(listOf(Grace.userNo), draft.cc)
        assertEquals(6, draft.respondWithinHours)
        assertEquals(emptyList<DepartmentId>(), draft.toDepartments)
    }
}
