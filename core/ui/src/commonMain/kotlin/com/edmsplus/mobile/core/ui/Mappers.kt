package com.edmsplus.mobile.core.ui

import com.edmsplus.mobile.core.designsystem.components.FileKindUi
import com.edmsplus.mobile.core.designsystem.components.PersonUi
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.navigation.Chat
import com.edmsplus.mobile.core.navigation.CircularDetail
import com.edmsplus.mobile.core.navigation.EdmsKey
import com.edmsplus.mobile.core.navigation.EventDetail
import com.edmsplus.mobile.core.navigation.FileDetail
import com.edmsplus.mobile.core.navigation.Folder
import com.edmsplus.mobile.core.navigation.LetterDetail
import com.edmsplus.mobile.core.navigation.MeetingDetail
import com.edmsplus.mobile.core.navigation.MemoDetail
import com.edmsplus.mobile.core.navigation.TaskDetail
import com.edmsplus.mobile.core.navigation.WebSignInRequest
import com.edmsplus.mobile.core.navigation.WorkflowDetail

/** [subtitle] defaults to the job title. The id is the user number, so selections map straight back to people. */
fun Person.toUi(subtitle: String? = jobTitle): PersonUi =
    PersonUi(id = userNo.value.toString(), name = name, subtitle = subtitle, colorKey = avatarSeed.toString())

fun FileKind.toUi(): FileKindUi = when (this) {
    FileKind.PDF -> FileKindUi.Pdf
    FileKind.WORD -> FileKindUi.Word
    FileKind.EXCEL -> FileKindUi.Excel
    FileKind.POWERPOINT -> FileKindUi.PowerPoint
    FileKind.IMAGE -> FileKindUi.Image
    FileKind.ARCHIVE -> FileKindUi.Archive
    FileKind.TEXT -> FileKindUi.Text
    FileKind.OTHER -> FileKindUi.Other
}

/** The screen that shows this item. */
fun ItemTarget.toNavKey(): EdmsKey = when (this) {
    is ItemTarget.Workflow -> WorkflowDetail(id.value)
    is ItemTarget.Memo -> MemoDetail(id.value)
    is ItemTarget.Letter -> LetterDetail(id.value)
    is ItemTarget.Circular -> CircularDetail(id.value)
    is ItemTarget.Task -> TaskDetail(id.value)
    is ItemTarget.File -> FileDetail(id.value)
    is ItemTarget.Folder -> Folder(id.value)
    is ItemTarget.Meeting -> MeetingDetail(id.value)
    is ItemTarget.Event -> EventDetail(id.value)
    is ItemTarget.Conversation -> Chat(id.value)
    is ItemTarget.WebSignIn -> WebSignInRequest(id.value)
}
