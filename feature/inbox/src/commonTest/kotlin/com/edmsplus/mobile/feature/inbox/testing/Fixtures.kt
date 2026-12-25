package com.edmsplus.mobile.feature.inbox.testing

import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.BodyBlock
import com.edmsplus.mobile.core.domain.CircularId
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.LetterId
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.RoleNo
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.communications.Addressee
import com.edmsplus.mobile.core.domain.communications.Circular
import com.edmsplus.mobile.core.domain.communications.Letter
import com.edmsplus.mobile.core.domain.communications.LetterDirection
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.communications.MemoPriority
import com.edmsplus.mobile.core.domain.communications.MemoResponse
import com.edmsplus.mobile.core.domain.communications.RecipientStatus
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.people.Department
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.people.Role
import kotlin.time.Instant

val Now: Instant = Instant.parse("2026-12-10T10:00:00Z")

fun person(no: Long, name: String, department: String = "Finance", departmentId: Long = 1, title: String = "Analyst") = Person(
    userNo = UserNo(no),
    name = name,
    email = "${name.lowercase().replace(' ', '.')}@example.com",
    jobTitle = title,
    department = department,
    departmentId = DepartmentId(departmentId),
    avatarSeed = no.toInt(),
)

val Me = person(1, "Amara Okello", "Operations", 5, "Operations Manager")
val Daniel = person(2, "Daniel Mwangi", "Finance", 1, "Head of Finance")
val Grace = person(3, "Grace Wanjiru", "Finance", 1)
val Priya = person(4, "Priya Nair", "Legal", 2, "Legal Counsel")
val Everyone = listOf(Me, Daniel, Grace, Priya)
val Departments = listOf(Department(DepartmentId(1), "Finance", 2), Department(DepartmentId(2), "Legal", 1), Department(DepartmentId(9), "Empty", 0))
val Roles = listOf(Role(RoleNo(1), "Head of Finance"), Role(RoleNo(2), "Head of Legal"))

fun memo(
    id: String,
    subject: String = "Subject $id",
    sender: Person = Daniel,
    sentByMe: Boolean = false,
    readAt: Instant? = null,
    required: RequiredResponse = RequiredResponse.READ,
    acknowledgedAt: Instant? = null,
    response: MemoResponse? = null,
    dueAt: Instant? = null,
    priority: MemoPriority = MemoPriority.NORMAL,
    recipients: List<RecipientStatus> = emptyList(),
) = Memo(
    id = MemoId(id),
    reference = "MEM/$id",
    subject = subject,
    body = listOf(BodyBlock.Paragraph("Body of $id")),
    preview = "Body of $id",
    sender = sender,
    to = listOf(Me),
    cc = emptyList(),
    thru = emptyList(),
    sentAt = Now,
    priority = priority,
    requiredResponse = required,
    responseDueAt = dueAt,
    sentByMe = sentByMe,
    readAt = readAt,
    acknowledgedAt = acknowledgedAt,
    response = response,
    attachments = listOf(Attachment(FileId("f-$id"), "file-$id.pdf", FileKind.PDF, 1024)),
    comments = emptyList(),
    recipients = recipients,
    pdfFileId = FileId("pdf-$id"),
)

private fun addressee(name: String) = Addressee(name, null, "Org", listOf("1 Road"))

fun letter(
    id: String,
    direction: LetterDirection = LetterDirection.IN_TRAY,
    requiresAcknowledgement: Boolean = false,
    readAt: Instant? = null,
    acknowledgedAt: Instant? = null,
) = Letter(
    id = LetterId(id),
    reference = "LET/$id",
    subject = "Letter $id",
    body = listOf(BodyBlock.Paragraph("Body")),
    preview = "Body",
    direction = direction,
    from = addressee("Sender"),
    to = addressee("Receiver"),
    registeredBy = Grace,
    sentAt = Now,
    expiresAt = null,
    requiresAcknowledgement = requiresAcknowledgement,
    readAt = readAt,
    acknowledgedAt = acknowledgedAt,
    attachments = emptyList(),
    pdfFileId = FileId("pdf-$id"),
)

fun circular(
    id: String,
    requiresAcknowledgement: Boolean = false,
    readAt: Instant? = null,
    acknowledgedAt: Instant? = null,
) = Circular(
    id = CircularId(id),
    reference = "CIR/$id",
    subject = "Circular $id",
    body = listOf(BodyBlock.Paragraph("Body")),
    preview = "Body",
    sender = Daniel,
    sentAt = Now,
    expiresAt = null,
    requiresAcknowledgement = requiresAcknowledgement,
    readAt = readAt,
    acknowledgedAt = acknowledgedAt,
    attachments = emptyList(),
)
