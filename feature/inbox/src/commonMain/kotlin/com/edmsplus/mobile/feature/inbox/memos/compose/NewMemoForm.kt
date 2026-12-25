package com.edmsplus.mobile.feature.inbox.memos.compose

import com.edmsplus.mobile.core.domain.DraftId
import com.edmsplus.mobile.core.domain.communications.DraftAttachment
import com.edmsplus.mobile.core.domain.communications.MemoDraft
import com.edmsplus.mobile.core.domain.communications.MemoPriority
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.core.domain.people.Person

/** Fields that can carry an error, in the order they appear on the form. */
enum class MemoField { To, Subject, Message, RespondWithin }

enum class MemoFieldError { RecipientsRequired, SubjectRequired, MessageRequired, HoursInvalid }

/** What the user has typed and picked. Everything here ends up in the [MemoDraft]. */
data class MemoForm(
    val to: List<Person> = emptyList(),
    val cc: List<Person> = emptyList(),
    val subject: String = "",
    val message: String = "",
    val attachments: List<DraftAttachment> = emptyList(),
    val priority: MemoPriority = MemoPriority.NORMAL,
    val requiredResponse: RequiredResponse = RequiredResponse.READ,
    /** Kept as typed so an empty or half-typed box is not rewritten under the user. */
    val respondWithinHours: String = "",
) {
    val needsHours: Boolean get() = requiredResponse != RequiredResponse.READ

    val isBlank: Boolean get() = to.isEmpty() && cc.isEmpty() && subject.isBlank() && message.isBlank() && attachments.isEmpty()

    fun toDraft(id: DraftId): MemoDraft = MemoDraft(
        id = id,
        toPeople = to.map { it.userNo },
        cc = cc.map { it.userNo },
        subject = subject,
        message = message,
        attachments = attachments,
        priority = priority,
        requiredResponse = requiredResponse,
        respondWithinHours = if (needsHours) respondWithinHours.trim().toIntOrNull() else null,
    )

    fun validate(): Map<MemoField, MemoFieldError> = buildMap {
        if (to.isEmpty()) put(MemoField.To, MemoFieldError.RecipientsRequired)
        if (subject.isBlank()) put(MemoField.Subject, MemoFieldError.SubjectRequired)
        if (message.isBlank()) put(MemoField.Message, MemoFieldError.MessageRequired)
        if (needsHours && respondWithinHours.trim().toIntOrNull() !in HOURS_RANGE) {
            put(MemoField.RespondWithin, MemoFieldError.HoursInvalid)
        }
    }

    companion object {
        val HOURS_RANGE = 1..720
        const val DEFAULT_HOURS = "24"
    }
}

/** The first field with an error, which the screen scrolls to. */
fun Map<MemoField, MemoFieldError>.firstField(): MemoField? = MemoField.entries.firstOrNull { it in this }
