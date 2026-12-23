package com.edmsplus.mobile.core.datafake.communications

import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.MemoId
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class MemoPdfTest {
    @Test
    fun `the PDF of a memo shows that memo`() = runTest {
        val env = Env(this, backgroundScope)
        val memo = env.memos.memo(MemoId("memo-year-end")).content()

        val pdf = env.documents.content(requireNotNull(memo.pdfFileId)).value()

        assertEquals("application/pdf", pdf.mimeType)
        val text = pdf.bytes.decodeToString()
        assertContains(text, "%PDF-1.4")
        assertContains(text, "(${memo.reference}) Tj")
        assertContains(text, memo.subject.take(40))
        assertContains(text, "From: ${memo.sender.name}")
        assertContains(text, "Date: ")
        assertContains(text, "%%EOF")
    }
}
