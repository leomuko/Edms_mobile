package com.edmsplus.mobile.core.datafake.websignin

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.error
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.DeviceId
import com.edmsplus.mobile.core.domain.notifications.NotificationKind
import com.edmsplus.mobile.core.domain.security.Base32
import com.edmsplus.mobile.core.domain.security.Totp
import com.edmsplus.mobile.core.domain.websignin.ApprovalOutcome
import com.edmsplus.mobile.core.domain.websignin.RequestStatus
import com.edmsplus.mobile.core.domain.websignin.SignInOutcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class WebSignInTest {
    private fun Env.wrong(): String = if (demo.currentWebSignInNumber.value == "11") "22" else "11"

    @Test
    fun `no request is pending until one is simulated`() = runTest {
        val env = Env(this, backgroundScope)
        assertNull(env.webSignIn.pendingRequest().first())
        assertNull(env.demo.currentWebSignInNumber.value)
        env.demo.simulateWebSignIn()
        val request = env.webSignIn.pendingRequest().first()
        assertNotNull(request)
        assertEquals(RequestStatus.PENDING, request.status)
        assertEquals(3, request.attemptsLeft)
        assertEquals(60.seconds, request.expiresAt - request.requestedAt)
        assertTrue(Regex("\\d\\d").matches(env.demo.currentWebSignInNumber.value.orEmpty()))
        assertTrue(env.notifications.notifications().content().any { it.kind == NotificationKind.WEB_SIGN_IN && !it.read })
    }

    @Test
    fun `a phone that is not set up gets no request`() = runTest {
        val env = Env(this, backgroundScope)
        env.webSignIn.turnOff().value()
        assertEquals(false, env.demo.simulateWebSignIn())
        assertNull(env.webSignIn.pendingRequest().first())
    }

    @Test
    fun `an expired request stays in the history after a new one arrives`() = runTest {
        val env = Env(this, backgroundScope)
        env.demo.simulateWebSignIn()
        val id = env.webSignIn.pendingRequest().first()!!.id
        delay(61.seconds)
        env.demo.simulateWebSignIn()
        val entries = env.webSignIn.history().content().filter { it.id == "h-${id.value}" }
        assertEquals(listOf(SignInOutcome.EXPIRED), entries.map { it.outcome })
    }

    @Test
    fun `the right number approves and writes history`() = runTest {
        val env = Env(this, backgroundScope)
        val historyBefore = env.webSignIn.history().content().size
        env.demo.simulateWebSignIn()
        val request = env.webSignIn.pendingRequest().first()!!
        val outcome = env.webSignIn.approve(request.id, env.demo.currentWebSignInNumber.value!!).value()
        assertEquals(ApprovalOutcome.Approved, outcome)
        assertEquals(RequestStatus.APPROVED, env.webSignIn.request(request.id).content().status)
        assertNull(env.webSignIn.pendingRequest().first())
        assertNull(env.demo.currentWebSignInNumber.value)
        val history = env.webSignIn.history().content()
        assertEquals(historyBefore + 1, history.size)
        assertEquals(SignInOutcome.APPROVED, history.first().outcome)
    }

    @Test
    fun `two wrong numbers count down and the third cancels the request`() = runTest {
        val env = Env(this, backgroundScope)
        env.demo.simulateWebSignIn()
        val id = env.webSignIn.pendingRequest().first()!!.id
        assertEquals(ApprovalOutcome.WrongNumber(2), env.webSignIn.approve(id, env.wrong()).value())
        assertEquals(ApprovalOutcome.WrongNumber(1), env.webSignIn.approve(id, env.wrong()).value())
        assertEquals(1, env.webSignIn.request(id).content().attemptsLeft)
        assertEquals(ApprovalOutcome.Cancelled, env.webSignIn.approve(id, env.wrong()).value())
        assertEquals(RequestStatus.CANCELLED, env.webSignIn.request(id).content().status)
        assertNull(env.webSignIn.pendingRequest().first())
        // The correct number no longer works once it is cancelled.
        assertEquals(DataError.Conflict, env.webSignIn.approve(id, "00").error())
    }

    @Test
    fun `the number must be two digits`() = runTest {
        val env = Env(this, backgroundScope)
        env.demo.simulateWebSignIn()
        val id = env.webSignIn.pendingRequest().first()!!.id
        for (bad in listOf("", "1", "123", "ab")) assertIs<DataError.Validation>(env.webSignIn.approve(id, bad).error())
        assertEquals(3, env.webSignIn.request(id).content().attemptsLeft)
    }

    @Test
    fun `a request expires after sixty seconds`() = runTest {
        val env = Env(this, backgroundScope)
        env.demo.simulateWebSignIn()
        val id = env.webSignIn.pendingRequest().first()!!.id
        delay(61.seconds)
        assertNull(env.webSignIn.pendingRequest().first())
        assertEquals(RequestStatus.EXPIRED, env.webSignIn.request(id).content().status)
        assertEquals(ApprovalOutcome.Expired, env.webSignIn.approve(id, "00").value())
    }

    @Test
    fun `denying and reporting end the request and a new request replaces an old one`() = runTest {
        val env = Env(this, backgroundScope)
        env.demo.simulateWebSignIn()
        val first = env.webSignIn.pendingRequest().first()!!.id
        env.demo.simulateWebSignIn()
        val second = env.webSignIn.pendingRequest().first()!!.id
        assertNotEquals(first, second)
        assertEquals(RequestStatus.CANCELLED, env.webSignIn.request(first).content().status)
        env.webSignIn.deny(second).value()
        assertEquals(RequestStatus.DENIED, env.webSignIn.request(second).content().status)
        env.demo.simulateWebSignIn()
        val third = env.webSignIn.pendingRequest().first()!!.id
        env.webSignIn.reportNotMe(third).value()
        assertEquals(SignInOutcome.REPORTED, env.webSignIn.history().content().first().outcome)
        assertEquals(DataError.NotFound, env.webSignIn.request(com.edmsplus.mobile.core.domain.SignInRequestId("none")).let { (it.first { s -> s !is LoadState.Loading } as LoadState.Failed).error })
    }

    @Test
    fun `setup code is accepted in any case or spacing and turns the feature on`() = runTest {
        val env = Env(this, backgroundScope)
        env.webSignIn.turnOff().value()
        assertFalse(env.webSignIn.status().content().enabled)
        assertTrue(env.webSignIn.devices().content().isEmpty())
        assertEquals(setOf("code"), (env.webSignIn.enrol("nope").error() as DataError.Validation).fields.keys)
        val codes = env.webSignIn.enrol(" nwh4 7qk2 ").value()
        assertEquals(8, codes.size)
        assertTrue(codes.none { it.used })
        assertTrue(env.webSignIn.status().content().enabled)
        assertTrue(env.webSignIn.devices().content().any { it.isThisPhone })
        assertEquals(codes, env.webSignIn.backupCodes().content())
    }

    @Test
    fun `removing a device works once and removing this phone turns the feature off`() = runTest {
        val env = Env(this, backgroundScope)
        env.webSignIn.removeDevice(DeviceId("dev-tablet")).value()
        assertEquals(DataError.NotFound, env.webSignIn.removeDevice(DeviceId("dev-tablet")).error())
        env.webSignIn.removeDevice(DeviceId("dev-phone")).value()
        assertFalse(env.webSignIn.status().content().enabled)
    }

    @Test
    fun `the offline code is a real totp that rolls over every thirty seconds`() = runTest {
        val env = Env(this, backgroundScope)
        val code = env.webSignIn.offlineCode().first()
        assertEquals(30, code.periodSeconds)
        assertTrue(Regex("\\d{6}").matches(code.code))
        val seconds = env.clock.now().epochSeconds
        assertEquals(Totp.generate(Base32.decode("NWHQK2PLMRVT3XZ6ADBCEF4G"), seconds), code.code)
        assertTrue(code.validUntil > env.clock.now())
    }
}
