package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.datafake.DemoController
import com.edmsplus.mobile.core.datafake.Scenario
import com.edmsplus.mobile.core.datafake.seed.Seed
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.MappedStateFlow
import com.edmsplus.mobile.core.domain.ConversationId
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.MeetingId
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.core.domain.NotificationId
import com.edmsplus.mobile.core.domain.SignInRequestId
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.notifications.Notification
import com.edmsplus.mobile.core.domain.notifications.NotificationKind
import com.edmsplus.mobile.core.domain.websignin.RequestStatus
import com.edmsplus.mobile.core.domain.websignin.SignInHistoryEntry
import com.edmsplus.mobile.core.domain.websignin.SignInOutcome
import com.edmsplus.mobile.core.domain.websignin.WebSignInRequest
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.StateFlow

internal class FakeDemoController(private val store: FakeStore, private val random: Random = Random.Default) : DemoController {
    override val scenario: StateFlow<Scenario> get() = store.scenario

    override fun setScenario(scenario: Scenario) {
        store.scenario.value = scenario
    }

    override val currentWebSignInNumber: StateFlow<String?> = MappedStateFlow(store.world) { w -> w.webSignIn.takeIf { it.enabled }?.latestPendingNumber() }

    private val browsers = listOf(Triple("Chrome", "Windows 11", "Riverton, Kenya"), Triple("Safari", "macOS", "Nairobi, Kenya"), Triple("Firefox", "Ubuntu", "Mombasa, Kenya"))
    private var simulatedRequests = 0

    override fun simulateWebSignIn(): Boolean {
        if (!store.world.value.webSignIn.enabled) return false
        val now = store.now()
        val (browser, os, place) = browsers[simulatedRequests++ % browsers.size]
        val id = SignInRequestId(store.newId("signin"))
        val request = WebSignInRequest(id, browser, os, place, "203.0.113.${random.nextInt(2, 250)}", now, now + 60.seconds, RequestStatus.PENDING, 3)
        val number = random.nextInt(10, 100).toString()
        store.update { w ->
            val d = w.webSignIn
            val expired = d.requests.filter { it.status == RequestStatus.PENDING && it.expiresAt <= now }
            w.copy(webSignIn = d.copy(
                requests = d.requests.map { if (it.status == RequestStatus.PENDING) it.copy(status = if (it.expiresAt <= now) RequestStatus.EXPIRED else RequestStatus.CANCELLED) else it } + request,
                history = d.history + expired.map { SignInHistoryEntry("h-${it.id.value}", SignInOutcome.EXPIRED, it.browser, it.os, it.location, it.expiresAt) },
                numbers = d.numbers + (id to number),
            ))
        }
        store.updateWs {
            it.copy(notifications = it.notifications + Notification(NotificationId(store.newId("n")), NotificationKind.WEB_SIGN_IN, "Are you trying to sign in?", "$browser on $os, $place", now, false, ItemTarget.WebSignIn(id)))
        }
        return true
    }

    override fun simulateNotification() {
        val w = store.world.value
        val n = w.simulatedNotifications
        val inNorthwind = w.activeWorkspaceId == Seed.NORTHWIND
        val now = store.now()
        val (kind, title, body, target) = if (inNorthwind) when (n % 6) {
            0 -> Canned(NotificationKind.APPROVAL, "Reminder: approval due soon", "Payment Run Authorisation: Friday Batch", ItemTarget.Workflow(WorkflowId("wf-payrun")))
            1 -> Canned(NotificationKind.MEMO, "New memo from Joseph Bett", "Network maintenance on Saturday night", ItemTarget.Memo(MemoId("memo-network")))
            2 -> Canned(NotificationKind.TASK, "Task assigned to you", "Sign off fire drill report, from Elena Rossi.", ItemTarget.Task(TaskId("task-fire-report")))
            3 -> Canned(NotificationKind.MENTION, "Zainab Kimani mentioned you", "Can Amara confirm the delivery date?", ItemTarget.Conversation(ConversationId("conv-proc-ops")))
            4 -> Canned(NotificationKind.MEETING, "Meeting starts soon", "Vendor performance review", ItemTarget.Meeting(MeetingId("mtg-vendor")))
            else -> Canned(NotificationKind.SYSTEM, "Scheduled maintenance tonight", "EDMS+ will be read-only from 23:00 to 23:30.", null)
        } else Canned(NotificationKind.SYSTEM, "Scheduled maintenance tonight", "EDMS+ will be read-only from 23:00 to 23:30.", null)
        store.update { it.copy(simulatedNotifications = n + 1) }
        store.updateWs { it.copy(notifications = it.notifications + Notification(NotificationId(store.newId("n")), kind, title, body, now, false, target)) }
    }

    private data class Canned(val kind: NotificationKind, val title: String, val body: String, val target: ItemTarget?)

    override fun clearSavedSignature() = store.update { it.copy(signature = null) }

    override fun reset() = store.reset()
}
