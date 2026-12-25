package com.edmsplus.mobile.core.datafake.home

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.error
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.NotificationId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class NotificationTest {
    @Test
    fun `the bell count follows read and unread`() = runTest {
        val env = Env(this, backgroundScope)
        val list = env.notifications.notifications().content()
        assertEquals(25, list.size)
        assertEquals(list.sortedByDescending { it.at }, list)
        val unread = list.count { !it.read }
        assertEquals(unread, env.notifications.unreadCount().first())
        assertEquals(unread, env.badges.counts().first().notifications)
        val target = list.first { !it.read }
        env.notifications.markRead(target.id).value()
        assertEquals(unread - 1, env.notifications.unreadCount().first())
        env.notifications.markUnread(target.id).value()
        assertEquals(unread, env.notifications.unreadCount().first())
        env.notifications.markAllRead().value()
        assertEquals(0, env.notifications.unreadCount().first())
        assertEquals(DataError.NotFound, env.notifications.markRead(NotificationId("none")).error())
    }

    @Test
    fun `simulating notifications adds unread items on top`() = runTest {
        val env = Env(this, backgroundScope)
        env.notifications.markAllRead().value()
        repeat(7) { env.demo.simulateNotification() }
        val list = env.notifications.notifications().content()
        assertEquals(32, list.size)
        assertEquals(7, list.count { !it.read })
        assertEquals(7, env.notifications.unreadCount().first())
        assertTrue(list.take(7).none { it.read })
        assertEquals(7, list.take(7).map { it.id }.toSet().size)
    }

    @Test
    fun `reset restores the seed but keeps the user signed in`() = runTest {
        val env = Env(this, backgroundScope)
        env.notifications.markAllRead().value()
        env.demo.reset()
        assertTrue(env.notifications.unreadCount().first() > 0)
        assertEquals("Northwind Holdings", (env.session.session.value as com.edmsplus.mobile.core.domain.session.Session.Active).workspace.name)
    }
}
