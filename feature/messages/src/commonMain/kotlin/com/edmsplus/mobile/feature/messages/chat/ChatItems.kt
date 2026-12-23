package com.edmsplus.mobile.feature.messages.chat

import com.edmsplus.mobile.core.domain.messages.Message
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime

private val GroupGap = 5.minutes

sealed interface ChatDay {
    data object Today : ChatDay
    data object Yesterday : ChatDay
    data class On(val date: LocalDate) : ChatDay
}

sealed interface ChatItem {
    val key: String

    data class DaySeparator(val day: ChatDay, val date: LocalDate) : ChatItem {
        override val key: String get() = "day-$date"
    }

    /** [firstInGroup] and [lastInGroup] bound a run of messages from one sender sent close together. */
    data class Bubble(
        val message: Message,
        val firstInGroup: Boolean,
        val lastInGroup: Boolean,
    ) : ChatItem {
        override val key: String get() = message.id.value
    }
}

/** [messages] oldest first, as the repository gives them; the result keeps that order. */
fun buildChatItems(messages: List<Message>, today: LocalDate, zone: TimeZone): List<ChatItem> {
    val dates = messages.map { it.sentAt.toLocalDateTime(zone).date }

    fun sameGroup(a: Int, b: Int): Boolean =
        dates[a] == dates[b] &&
            messages[a].sender.userNo == messages[b].sender.userNo &&
            messages[b].sentAt - messages[a].sentAt <= GroupGap

    return buildList {
        messages.forEachIndexed { index, message ->
            val date = dates[index]
            if (index == 0 || dates[index - 1] != date) add(ChatItem.DaySeparator(dayOf(date, today), date))
            add(
                ChatItem.Bubble(
                    message = message,
                    firstInGroup = index == 0 || !sameGroup(index - 1, index),
                    lastInGroup = index == messages.lastIndex || !sameGroup(index, index + 1),
                ),
            )
        }
    }
}

private fun dayOf(date: LocalDate, today: LocalDate): ChatDay = when (date) {
    today -> ChatDay.Today
    today.minus(1, DateTimeUnit.DAY) -> ChatDay.Yesterday
    else -> ChatDay.On(date)
}
