package com.edmsplus.mobile.core.datafake.communications

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.error
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.CircularId
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.DraftId
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.LetterId
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.communications.CircularFilter
import com.edmsplus.mobile.core.domain.communications.LetterFilter
import com.edmsplus.mobile.core.domain.communications.MemoDraft
import com.edmsplus.mobile.core.domain.communications.MemoFilter
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

private val ACK = MemoId("memo-year-end")
private val FEEDBACK = MemoId("memo-q1-plan")
private val READ_ONLY = MemoId("memo-closure")

class MemoTest {
    @Test
    fun `the seed has memos that need acknowledgement feedback and nothing`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(RequiredResponse.ACKNOWLEDGE, env.memos.memo(ACK).content().requiredResponse)
        assertEquals(RequiredResponse.FEEDBACK, env.memos.memo(FEEDBACK).content().requiredResponse)
        val readOnly = env.memos.memo(READ_ONLY).content()
        assertEquals(RequiredResponse.READ, readOnly.requiredResponse)
        assertFalse(readOnly.needsAction)
        assertEquals(0, readOnly.attachments.size)
        assertEquals(6, env.memos.memo(FEEDBACK).content().attachments.size)
        assertEquals(16, env.memos.memos(MemoFilter.INBOX, limit = 100).content().total + env.memos.memos(MemoFilter.SENT).content().total)
    }

    @Test
    fun `acknowledging updates the needs action filter counts home and badges`() = runTest {
        val env = Env(this, backgroundScope)
        val before = env.memos.counts().content()
        val homeBefore = env.home.needsAction().content().total
        val badgesBefore = env.badges.counts().first()
        assertTrue(env.memos.memos(MemoFilter.NEEDS_ACTION).content().items.any { it.id == ACK })

        env.memos.acknowledge(ACK).value()

        val memo = env.memos.memo(ACK).content()
        assertNotNull(memo.acknowledgedAt)
        assertNotNull(memo.readAt)
        assertFalse(memo.needsAction)
        assertFalse(env.memos.memos(MemoFilter.NEEDS_ACTION).content().items.any { it.id == ACK })
        assertEquals(before.needsAction - 1, env.memos.counts().content().needsAction)
        assertEquals(before.unread - 1, env.memos.counts().content().unread)
        assertEquals(homeBefore - 1, env.home.needsAction().content().total)
        assertEquals(badgesBefore.unreadMemos - 1, env.badges.counts().first().unreadMemos)
        assertEquals(badgesBefore.inbox - 1, env.badges.counts().first().inbox)
        assertTrue(env.notifications.notifications().content().first { it.target == ItemTarget.Memo(ACK) }.read)
    }

    @Test
    fun `opening a memo marks it read and it can be marked unread again`() = runTest {
        val env = Env(this, backgroundScope)
        val id = MemoId("memo-network")
        assertTrue(env.memos.memo(id).content().isUnread)
        env.memos.markRead(id).value()
        assertFalse(env.memos.memo(id).content().isUnread)
        env.memos.markUnread(id).value()
        assertTrue(env.memos.memo(id).content().isUnread)
        assertTrue(env.memos.memos(MemoFilter.UNREAD).content().items.any { it.id == id })
    }

    @Test
    fun `acknowledging a read-only memo or responding to an acknowledge memo is refused`() = runTest {
        val env = Env(this, backgroundScope)
        assertIs<DataError.Validation>(env.memos.acknowledge(READ_ONLY).error())
        assertIs<DataError.Validation>(env.memos.respond(ACK, "text").error())
        assertEquals(DataError.NotFound, env.memos.acknowledge(MemoId("none")).error())
    }

    @Test
    fun `feedback needs text and then stops needing action`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(setOf("text"), (env.memos.respond(FEEDBACK, " ").error() as DataError.Validation).fields.keys)
        env.memos.respond(FEEDBACK, "Staffing is fine; facilities needs more time.").value()
        val memo = env.memos.memo(FEEDBACK).content()
        assertEquals("Staffing is fine; facilities needs more time.", memo.response?.text)
        assertFalse(memo.needsAction)
    }

    @Test
    fun `comments are added to the discussion`() = runTest {
        val env = Env(this, backgroundScope)
        val before = env.memos.memo(FEEDBACK).content().comments.size
        val comment = env.memos.comment(FEEDBACK, " Thanks ").value()
        assertEquals("Thanks", comment.text)
        assertEquals(before + 1, env.memos.memo(FEEDBACK).content().comments.size)
        assertIs<DataError.Validation>(env.memos.comment(FEEDBACK, "").error())
    }

    @Test
    fun `a sent memo shows how many recipients read it`() = runTest {
        val env = Env(this, backgroundScope)
        val sent = env.memos.memo(MemoId("memo-site-visit")).content()
        assertTrue(sent.sentByMe)
        assertTrue(sent.recipients.size > 8)
        assertEquals(8, sent.readCount)
        assertTrue(env.memos.memos(MemoFilter.SENT).content().items.all { it.sentByMe })
        assertFalse(sent.isUnread)
    }

    @Test
    fun `paging returns more as the limit grows`() = runTest {
        val env = Env(this, backgroundScope)
        val first = env.memos.memos(MemoFilter.INBOX, limit = 5).content()
        assertEquals(5, first.items.size)
        assertTrue(first.hasMore)
        val all = env.memos.memos(MemoFilter.INBOX, limit = 50).content()
        assertFalse(all.hasMore)
        assertEquals(first.total, all.items.size)
        assertEquals(all.items.sortedByDescending { it.sentAt }, all.items)
        assertEquals(1, env.memos.memos(MemoFilter.INBOX, query = "closure").content().items.size)
    }

    @Test
    fun `drafts autosave and a blank draft is not kept`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(2, env.memos.drafts().content().size)
        val draft = MemoDraft(DraftId("d-new"), subject = "Hello")
        env.memos.saveDraft(draft).value()
        assertEquals(3, env.memos.drafts().content().size)
        env.memos.saveDraft(draft.copy(subject = "")).value()
        assertEquals(2, env.memos.drafts().content().size)
        assertEquals(DataError.NotFound, env.memos.draft(DraftId("d-new")).error())
        env.memos.discardDraft(DraftId("draft-holiday-rota")).value()
        assertEquals(listOf(DraftId("draft-early")), env.memos.drafts().content().map { it.id })
        assertEquals(1, env.memos.counts().content().drafts)
    }

    @Test
    fun `sending validates each field then creates a sent memo and removes the draft`() = runTest {
        val env = Env(this, backgroundScope)
        val empty = env.memos.send(MemoDraft(DraftId("x"))).error() as DataError.Validation
        assertEquals(setOf("to", "subject", "message"), empty.fields.keys)
        val needsHours = MemoDraft(DraftId("x"), toPeople = listOf(UserNo(2)), subject = "S", message = "M", requiredResponse = RequiredResponse.ACKNOWLEDGE)
        assertEquals(setOf("respondWithinHours"), (env.memos.send(needsHours).error() as DataError.Validation).fields.keys)

        val draft = needsHours.copy(id = DraftId("draft-holiday-rota"), respondWithinHours = 24, toDepartments = listOf(DepartmentId(1)), toPeople = listOf(UserNo(2), UserNo(1)))
        val recipients = env.memos.resolveRecipients(draft).value()
        assertEquals(setOf(2L, 7L, 9L, 15L), recipients.map { it.userNo.value }.toSet())

        val memo = env.memos.send(draft).value()
        assertEquals(recipients.size, memo.recipients.size)
        assertEquals(0, memo.readCount)
        assertNotNull(memo.responseDueAt)
        assertTrue(env.memos.memos(MemoFilter.SENT).content().items.any { it.id == memo.id })
        assertTrue(env.memos.drafts().content().none { it.id == DraftId("draft-holiday-rota") })
    }
}

class LetterAndCircularTest {
    @Test
    fun `letters split into in tray unread and out tray and acknowledgement is tracked`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(6, env.letters.letters(LetterFilter.IN_TRAY).content().size)
        assertEquals(3, env.letters.letters(LetterFilter.OUT_TRAY).content().size)
        val counts = env.letters.counts().content()
        assertEquals(3, counts.unread)
        assertEquals(3, counts.needsAction)

        val id = LetterId("letter-rent-review")
        val homeBefore = env.home.needsAction().content().total
        env.letters.acknowledge(id).value()
        assertNotNull(env.letters.letter(id).content().acknowledgedAt)
        assertEquals(homeBefore - 1, env.home.needsAction().content().total)
        assertEquals(counts.unread - 1, env.letters.counts().content().unread)
        assertIs<DataError.Validation>(env.letters.acknowledge(LetterId("letter-tax")).error())
        assertIs<DataError.Validation>(env.letters.acknowledge(LetterId("letter-renewal")).error())
    }

    @Test
    fun `letters carry reference addressee block and optional expiry`() = runTest {
        val env = Env(this, backgroundScope)
        val letter = env.letters.letter(LetterId("letter-rent-review")).content()
        assertTrue(letter.reference.startsWith("NWH/IN/2026/"))
        assertEquals("Harbour Estates Ltd", letter.from.organization)
        assertNotNull(letter.expiresAt)
        assertNull(env.letters.letter(LetterId("letter-tax")).content().expiresAt)
    }

    @Test
    fun `circulars acknowledge and read state feed the counts`() = runTest {
        val env = Env(this, backgroundScope)
        val counts = env.circulars.counts().content()
        assertEquals(7, env.circulars.circulars().content().size)
        assertEquals(3, counts.unread)
        assertEquals(2, counts.needsAction)
        env.circulars.markRead(CircularId("circ-holiday")).value()
        assertEquals(2, env.circulars.counts().content().unread)
        env.circulars.acknowledge(CircularId("circ-security")).value()
        assertEquals(1, env.circulars.counts().content().needsAction)
        assertIs<DataError.Validation>(env.circulars.acknowledge(CircularId("circ-parking")).error())
        assertEquals(listOf(CircularId("circ-parking")), env.circulars.circulars(CircularFilter.UNREAD).content().map { it.id })
    }
}
