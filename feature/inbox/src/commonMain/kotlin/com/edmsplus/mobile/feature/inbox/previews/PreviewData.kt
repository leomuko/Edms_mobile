package com.edmsplus.mobile.feature.inbox.previews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.CircularId
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.LetterId
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.communications.Addressee
import com.edmsplus.mobile.core.domain.communications.Circular
import com.edmsplus.mobile.core.domain.communications.Letter
import com.edmsplus.mobile.core.domain.communications.LetterDirection
import com.edmsplus.mobile.core.domain.communications.Memo
import com.edmsplus.mobile.core.domain.communications.MemoPriority
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.parseBody
import com.edmsplus.mobile.core.domain.people.Person
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** Invented sample content for previews only. */
internal object PreviewData {
    val now: Instant = Instant.parse("2026-12-10T10:00:00Z")

    val sender = Person(UserNo(2), "Nadia Example", "nadia@example.com", "Finance Lead", "Finance", DepartmentId(1), 3)
    val reader = Person(UserNo(1), "Sam Sample", "sam@example.com", "Manager", "Operations", DepartmentId(2), 5)

    private val body = parseBody("Please review the figures before Friday.\n\n- Travel\n- Equipment")
    private val attachments = listOf(Attachment(FileId("f"), "Quarterly budget summary.pdf", FileKind.PDF, 184_000))

    val memo = Memo(
        MemoId("m"), "MEM/FIN/2026/014", "Budget review for the next quarter", body, "Please review the figures before Friday.",
        sender, listOf(reader), emptyList(), emptyList(), now - 2.hours, MemoPriority.HIGH, RequiredResponse.ACKNOWLEDGE,
        now + 4.hours, false, null, null, null, attachments, emptyList(), emptyList(), FileId("pdf"),
    )

    private val party = Addressee("Alex Placeholder", "Director", "Example Supplies", listOf("1 Sample Road"))

    val letter = Letter(
        LetterId("l"), "LET/2026/032", "Renewal of the service agreement", body, "Please review the figures.",
        LetterDirection.IN_TRAY, party, party, reader, now - 30.hours, now + 240.hours, true, null, null, attachments, FileId("pdf"),
    )

    val circular = Circular(
        CircularId("c"), "CIR/2026/005", "Office closure over the holidays", body, "The office closes on 24 December.",
        sender, now - 50.hours, null, true, null, null, emptyList(),
    )
}

@Composable
internal fun PreviewTheme(dark: Boolean, content: @Composable () -> Unit) {
    EdmsTheme(darkTheme = dark) {
        Box(Modifier.background(EdmsTheme.colors.background)) { content() }
    }
}
