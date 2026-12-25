package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.datafake.seed.SeedDocuments
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.needsAction
import com.edmsplus.mobile.core.domain.AssistantMessageId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.tools.AssistantLink
import com.edmsplus.mobile.core.domain.tools.AssistantMessage
import com.edmsplus.mobile.core.domain.tools.AssistantRepository
import com.edmsplus.mobile.core.domain.tools.AssistantRole
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class FakeAssistantRepository(private val store: FakeStore) : AssistantRepository {
    override val suggestions = listOf(
        "What needs my action today?",
        "Summarise my unread memos",
        "Which tasks are overdue?",
        "Find the travel and expense policy",
    )

    override fun messages(): Flow<List<AssistantMessage>> = store.world.map { it.ws.assistant }

    private class Answer(val text: String, val links: List<AssistantLink>)

    private fun answer(question: String): Answer {
        val w = store.world.value
        val q = question.lowercase()
        val now = store.now()
        return when {
            "action" in q || "approve" in q || "approval" in q || "waiting" in q -> {
                val items = w.needsAction(now, store.startOfToday())
                if (items.isEmpty()) Answer("You're all caught up. Nothing is waiting for you right now.", emptyList())
                else Answer(
                    "${items.size} items need your action. The most urgent is \"${items.first().title}\". Here are the first ones:",
                    items.take(3).map { AssistantLink(it.title, it.target) },
                )
            }
            "memo" in q || "unread" in q -> {
                val unread = w.ws.memos.filter { it.isUnread }.sortedByDescending { it.sentAt }
                if (unread.isEmpty()) Answer("You have no unread memos.", emptyList())
                else Answer("You have ${unread.size} unread memos. The newest is \"${unread.first().subject}\" from ${unread.first().sender.name}.", unread.take(3).map { AssistantLink(it.subject, ItemTarget.Memo(it.id)) })
            }
            "task" in q || "overdue" in q || "due" in q -> {
                val overdue = w.ws.tasks.filter { t -> !t.isDone && t.dueAt?.let { it < now } == true }.sortedBy { it.dueAt }
                if (overdue.isEmpty()) Answer("None of your tasks are overdue.", emptyList())
                else Answer("${overdue.size} tasks are overdue, the oldest is \"${overdue.first().title}\".", overdue.take(3).map { AssistantLink(it.title, ItemTarget.Task(it.id)) })
            }
            "policy" in q || "travel" in q || "expense" in q -> {
                val file = w.ws.files.firstOrNull { it.id.value == SeedDocuments.POLICY_FILE }
                if (file == null) Answer("I could not find a matching document in this workspace.", emptyList())
                else Answer("The Travel and Expense Policy sets daily allowances by destination band and approval limits by trip cost. Economy class is standard for flights under six hours.", listOf(AssistantLink(file.name, ItemTarget.File(FileId(file.id.value)))))
            }
            else -> Answer("I can help with approvals, memos, tasks and finding documents. Try asking what needs your action today.", emptyList())
        }
    }

    override suspend fun ask(question: String): DataResult<Unit> {
        if (question.isBlank()) return DataResult.Failure(DataError.Validation(mapOf("question" to "Ask a question")))
        store.gate()?.let { return DataResult.Failure(it) }
        val now = store.now()
        val user = AssistantMessage(AssistantMessageId(store.newId("am")), AssistantRole.USER, question.trim(), emptyList(), false, now)
        val reply = answer(question)
        val assistant = AssistantMessage(AssistantMessageId(store.newId("am")), AssistantRole.ASSISTANT, "", emptyList(), true, now)
        store.updateWs { it.copy(assistant = it.assistant + user + assistant) }
        val step: Duration = if (store.config.latency.delayFor(store.scenario.value) > Duration.ZERO) 45.milliseconds else Duration.ZERO
        val words = reply.text.split(' ')
        var completed = false
        try {
            for (i in words.indices step 3) {
                delay(step)
                val partial = words.take(i + 3).joinToString(" ")
                store.updateWs { it.copy(assistant = it.assistant.map { m -> if (m.id == assistant.id) m.copy(text = partial) else m }) }
            }
            completed = true
        } finally {
            // Also runs when the user stops the answer: keep what arrived and stop streaming.
            store.updateWs {
                it.copy(
                    assistant = it.assistant.map { m ->
                        if (m.id != assistant.id) m else m.copy(streaming = false, text = if (completed) reply.text else m.text, links = if (completed) reply.links else emptyList())
                    },
                )
            }
        }
        return DataResult.Success(Unit)
    }

    override suspend fun clear() = store.updateWs { it.copy(assistant = emptyList()) }
}
