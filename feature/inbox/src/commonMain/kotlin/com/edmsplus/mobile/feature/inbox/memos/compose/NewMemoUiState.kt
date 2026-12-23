package com.edmsplus.mobile.feature.inbox.memos.compose

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.components.PersonGroupUi
import com.edmsplus.mobile.core.domain.communications.DraftAttachment
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.communications.MemoPriority
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.core.domain.people.Department
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.people.Role
import com.edmsplus.mobile.core.platform.PickedFile

/** Everyone the memo can go to, and the shortcuts that select many people at once. */
data class Directory(val people: List<Person>, val departments: List<Department>, val roles: List<Role>) {
    /**
     * Departments, then roles that have someone in them. ASSUMPTION(api): a role is held by the people whose job
     * title is the role name, because the directory has no role membership list.
     */
    val groups: List<PersonGroupUi> by lazy {
        val departmentGroups = departments.mapNotNull { department ->
            val members = people.filter { it.departmentId == department.id }.map { it.userNo.value.toString() }.toSet()
            members.takeIf { it.isNotEmpty() }?.let { PersonGroupUi("department:${department.id.value}", department.name, it) }
        }
        val roleGroups = roles.mapNotNull { role ->
            val members = people.filter { it.jobTitle.equals(role.name, ignoreCase = true) }.map { it.userNo.value.toString() }.toSet()
            members.takeIf { it.isNotEmpty() }?.let { PersonGroupUi("role:${role.roleNo.value}", role.name, it) }
        }
        departmentGroups + roleGroups
    }
}

enum class SaveStatus { Idle, Saving, Saved, Failed }

enum class RecipientList { To, Cc }

/** One thing in front of the form at a time. */
sealed interface MemoOverlay {
    data object None : MemoOverlay

    data class Recipients(val list: RecipientList) : MemoOverlay

    data object Attachments : MemoOverlay

    /** Asked when leaving a form that has content. */
    data object LeavePrompt : MemoOverlay

    data object DiscardConfirm : MemoOverlay

    data class SendConfirm(val recipientCount: Int) : MemoOverlay
}

enum class Busy { None, Checking, Sending }

data class SentMemo(val memo: Memo, val recipientCount: Int)

data class NewMemoUiState(
    val restoring: Boolean = true,
    val loadError: DataError? = null,
    val form: MemoForm = MemoForm(),
    val errors: Map<MemoField, MemoFieldError> = emptyMap(),
    val directory: LoadState<Directory> = LoadState.Loading,
    /** How many people the memo would reach once departments are expanded. Null until counted. */
    val recipientCount: Int? = null,
    val saveStatus: SaveStatus = SaveStatus.Idle,
    val overlay: MemoOverlay = MemoOverlay.None,
    val busy: Busy = Busy.None,
    val sent: SentMemo? = null,
    /** Name of the device file being uploaded. Sending waits for it, so the memo cannot leave without it. */
    val uploading: String? = null,
) {
    val canSend: Boolean get() = busy == Busy.None && !restoring && sent == null && uploading == null
}

sealed interface NewMemoAction {
    data class OpenRecipients(val list: RecipientList) : NewMemoAction

    data class RecipientsPicked(val list: RecipientList, val userIds: Set<String>) : NewMemoAction

    data class RemoveRecipient(val list: RecipientList, val person: Person) : NewMemoAction

    data class SubjectChanged(val text: String) : NewMemoAction

    data class MessageChanged(val text: String) : NewMemoAction

    data object OpenAttachments : NewMemoAction

    data class DeviceFilesPicked(val files: List<PickedFile>) : NewMemoAction

    data class AttachmentPicked(val attachment: DraftAttachment) : NewMemoAction

    data class RemoveAttachment(val attachment: DraftAttachment) : NewMemoAction

    data class PriorityChanged(val priority: MemoPriority) : NewMemoAction

    data class RequiredResponseChanged(val response: RequiredResponse) : NewMemoAction

    data class HoursChanged(val text: String) : NewMemoAction

    data object DismissOverlay : NewMemoAction

    data object Back : NewMemoAction

    data object KeepDraftAndLeave : NewMemoAction

    data object AskDiscard : NewMemoAction

    data object ConfirmDiscard : NewMemoAction

    data object Send : NewMemoAction

    data object ConfirmSend : NewMemoAction

    data object Retry : NewMemoAction

    data object RetryDirectory : NewMemoAction
}

sealed interface NewMemoEffect {
    data class ScrollTo(val field: MemoField) : NewMemoEffect

    data class Failed(val error: DataError) : NewMemoEffect

    /** [draftKept] is true when a draft stays behind, so the Inbox can say so. */
    data class Leave(val draftKept: Boolean = false) : NewMemoEffect
}
