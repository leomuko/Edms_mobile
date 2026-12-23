package com.edmsplus.mobile.feature.messages.chat

import com.edmsplus.mobile.feature.messages.ME
import com.edmsplus.mobile.feature.messages.T0
import com.edmsplus.mobile.feature.messages.message
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

class ChatItemsTest {
    private val today = LocalDate(2026, 12, 23)

    @Test
    fun `days get separators and close messages from one sender are grouped`() {
        val items = buildChatItems(
            listOf(
                message("1", at = T0 - 1.days),
                message("2", at = T0 - 20.minutes),
                message("3", at = T0 - 18.minutes),
                message("4", at = T0),
                message("5", ME, at = T0),
            ),
            today,
            TimeZone.UTC,
        )
        val days = items.filterIsInstance<ChatItem.DaySeparator>().map { it.day }
        assertEquals(listOf(ChatDay.Yesterday, ChatDay.Today), days)
        val bubbles = items.filterIsInstance<ChatItem.Bubble>()
        assertEquals(listOf(true, true, false, true, true), bubbles.map { it.firstInGroup })
        assertEquals(listOf(true, false, true, true, true), bubbles.map { it.lastInGroup })
    }
}
