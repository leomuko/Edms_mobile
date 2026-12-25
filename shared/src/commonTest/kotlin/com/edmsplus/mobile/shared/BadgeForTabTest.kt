package com.edmsplus.mobile.shared

import com.edmsplus.mobile.core.domain.home.BadgeCounts
import com.edmsplus.mobile.core.navigation.Tab
import kotlin.test.Test
import kotlin.test.assertEquals

class BadgeForTabTest {
    private val counts = BadgeCounts(home = 4, inbox = 7, unreadMemos = 3, unreadLetters = 2, unreadCirculars = 2, notifications = 9, messages = 1, workflowsAwaiting = 5)

    @Test
    fun `tabs show the matching count`() {
        assertEquals(4, counts.forTab(Tab.Home))
        assertEquals(7, counts.forTab(Tab.Inbox))
        assertEquals(5, counts.forTab(Tab.Work))
    }

    @Test
    fun `documents and more never show a badge`() {
        assertEquals(0, counts.forTab(Tab.Documents))
        assertEquals(0, counts.forTab(Tab.More))
    }
}
