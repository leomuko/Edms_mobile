package com.edmsplus.mobile.feature.inbox.letters

import com.edmsplus.mobile.core.domain.communications.CircularFilter
import com.edmsplus.mobile.core.domain.communications.LetterFilter
import com.edmsplus.mobile.feature.inbox.circulars.circularEmptyText
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_circulars_needs_action_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_circulars_unread_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_empty_letters_unread_message
import kotlin.test.Test
import kotlin.test.assertEquals

class EmptyTextTest {
    @Test
    fun lettersAndCircularsHaveTheirOwnWordingPerChip() {
        assertEquals(Res.string.inbox_empty_letters_unread_message, letterEmptyText(LetterFilter.UNREAD).message)
        assertEquals(Res.string.inbox_empty_circulars_unread_message, circularEmptyText(CircularFilter.UNREAD).message)
        assertEquals(Res.string.inbox_empty_circulars_needs_action_message, circularEmptyText(CircularFilter.NEEDS_ACTION).message)
    }
}
