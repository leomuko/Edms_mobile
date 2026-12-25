package com.edmsplus.mobile.feature.home.notifications

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.NotificationId
import com.edmsplus.mobile.core.navigation.MemoDetail
import com.edmsplus.mobile.feature.home.FakeNotificationRepository
import com.edmsplus.mobile.feature.home.MainDispatcherTest
import com.edmsplus.mobile.feature.home.notification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone

internal class NotificationsViewModelTest : MainDispatcherTest() {
    private val repo = FakeNotificationRepository()
    private val now = Instant.parse("2026-12-23T10:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }

    private fun viewModel() = NotificationsViewModel(repo, clock) { TimeZone.UTC }

    private val earlyToday = notification("today-early", Instant.parse("2026-12-23T00:30:00Z"))
    private val lateToday = notification("today-late", Instant.parse("2026-12-23T09:00:00Z"), read = true)
    private val yesterday = notification("yesterday", Instant.parse("2026-12-22T23:59:00Z"))
    private val older = notification("older", Instant.parse("2026-12-10T12:00:00Z"), read = true)

    @Test
    fun groupsByCalendarDayRelativeToNowNewestFirst() {
        val sections = listOf(older, earlyToday, yesterday, lateToday).groupedByDay(now, TimeZone.UTC)

        assertEquals(listOf(DayGroup.Today, DayGroup.Yesterday, DayGroup.Earlier), sections.map { it.group })
        assertEquals(listOf("today-late", "today-early"), sections[0].items.map { it.id.value })
    }

    @Test
    fun emptyGroupsAreLeftOut() {
        val sections = listOf(older).groupedByDay(now, TimeZone.UTC)
        assertEquals(listOf(DayGroup.Earlier), sections.map { it.group })
    }

    @Test
    fun dayBoundaryFollowsTheTimeZone() {
        // 23:30 UTC on the 22nd is already the 23rd in Nairobi (UTC+3).
        val lateEvening = notification("late", Instant.parse("2026-12-22T23:30:00Z"))
        val nairobi = TimeZone.of("Africa/Nairobi")
        assertEquals(DayGroup.Today, listOf(lateEvening).groupedByDay(now, nairobi).single().group)
        assertEquals(DayGroup.Yesterday, listOf(lateEvening).groupedByDay(now, TimeZone.UTC).single().group)
    }

    @Test
    fun unreadTabShowsOnlyUnreadAndCountsThem() = runTest(dispatcher) {
        repo.list.value = LoadState.Content(listOf(earlyToday, lateToday, yesterday, older))
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(2, vm.state.value.unreadCount)
        assertEquals(4, vm.state.value.sections.sumOf { it.items.size })

        vm.onAction(NotificationsAction.SelectTab(NotificationTab.Unread))
        assertEquals(setOf("today-early", "yesterday"), vm.state.value.sections.flatMap { it.items }.map { it.id.value }.toSet())
    }

    @Test
    fun tappingAnUnreadItemMarksItReadThenOpensItsTarget() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(NotificationsAction.Open(earlyToday))
            advanceUntilIdle()
            assertEquals(NotificationsEffect.Open(MemoDetail("memo-today-early")), awaitItem())
        }
        assertEquals(listOf(NotificationId("today-early")), repo.markedRead)
    }

    @Test
    fun tappingAReadItemOnlyOpensIt() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(NotificationsAction.Open(lateToday))
            advanceUntilIdle()
            assertEquals(NotificationsEffect.Open(MemoDetail("memo-today-late")), awaitItem())
        }
        assertTrue(repo.markedRead.isEmpty())
    }

    @Test
    fun itemWithoutTargetIsMarkedReadAndStays() = runTest(dispatcher) {
        val info = notification("info", Instant.parse("2026-12-23T08:00:00Z"), target = null)
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(NotificationsAction.Open(info))
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(listOf(NotificationId("info")), repo.markedRead)
    }

    @Test
    fun swipeTogglesReadAndUnread() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(NotificationsAction.ToggleRead(earlyToday))
        vm.onAction(NotificationsAction.ToggleRead(lateToday))
        advanceUntilIdle()

        assertEquals(listOf(NotificationId("today-early")), repo.markedRead)
        assertEquals(listOf(NotificationId("today-late")), repo.markedUnread)
    }

    @Test
    fun failedToggleIsReported() = runTest(dispatcher) {
        repo.markResult = DataResult.Failure(DataError.Offline)
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(NotificationsAction.ToggleRead(earlyToday))
            advanceUntilIdle()
            assertEquals(NotificationsEffect.Failed(DataError.Offline), awaitItem())
        }
    }

    @Test
    fun markAllReadDoesNothingWhenNothingIsUnread() = runTest(dispatcher) {
        repo.list.value = LoadState.Content(listOf(lateToday, older))
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(NotificationsAction.MarkAllRead)
        advanceUntilIdle()
        assertEquals(0, repo.markAllCalls)
    }

    @Test
    fun markAllReadConfirmsWhenSomethingWasUnread() = runTest(dispatcher) {
        repo.list.value = LoadState.Content(listOf(earlyToday, yesterday))
        val vm = viewModel()
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(NotificationsAction.MarkAllRead)
            advanceUntilIdle()
            assertEquals(NotificationsEffect.AllMarkedRead, awaitItem())
        }
        assertEquals(1, repo.markAllCalls)
    }

    @Test
    fun listUpdatesLiveWhenAnItemIsReadElsewhere() = runTest(dispatcher) {
        repo.list.value = LoadState.Content(listOf(earlyToday))
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(1, vm.state.value.unreadCount)

        repo.list.value = LoadState.Content(listOf(earlyToday.copy(read = true)))
        advanceUntilIdle()
        assertEquals(0, vm.state.value.unreadCount)
    }
}
