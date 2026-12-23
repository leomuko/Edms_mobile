package com.edmsplus.mobile.core.domain

import kotlin.jvm.JvmInline

/*
 * Typed ids. The API uses UUID strings for items and numbers for tenants, users and departments;
 * ASSUMPTION(api): the same split here. Navigation keys carry the raw `value` as a String.
 */

/** Tenant number. Also what the user sees as "Organization ID". */
@JvmInline value class WorkspaceId(val value: Long)

@JvmInline value class UserNo(val value: Long)

@JvmInline value class DepartmentId(val value: Long)

@JvmInline value class RoleNo(val value: Long)

@JvmInline value class InvitationId(val value: String)

@JvmInline value class JoinRequestId(val value: String)

@JvmInline value class FolderId(val value: String) {
    companion object {
        /** The synthetic top level of "Documents". Pass it wherever a folder id is expected. */
        val Root = FolderId("root")
    }
}

@JvmInline value class FileId(val value: String)

@JvmInline value class VersionId(val value: String)

@JvmInline value class WorkflowId(val value: String)

@JvmInline value class MemoId(val value: String)

@JvmInline value class DraftId(val value: String)

@JvmInline value class LetterId(val value: String)

@JvmInline value class CircularId(val value: String)

@JvmInline value class TaskId(val value: String)

@JvmInline value class CommentId(val value: String)

@JvmInline value class NotificationId(val value: String)

@JvmInline value class ConversationId(val value: String)

@JvmInline value class MessageId(val value: String)

@JvmInline value class EventId(val value: String)

@JvmInline value class MeetingId(val value: String)

@JvmInline value class MeetingActionId(val value: String)

@JvmInline value class TeamId(val value: String)

@JvmInline value class DelegationId(val value: String)

@JvmInline value class DeletedItemId(val value: String)

@JvmInline value class SignInRequestId(val value: String)

@JvmInline value class DeviceId(val value: String)

@JvmInline value class AssistantMessageId(val value: String)
