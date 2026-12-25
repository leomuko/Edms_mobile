package com.edmsplus.mobile.core.datafake

import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext

/** What every read and action of the fake repositories does. */
enum class Scenario {
    /** Realistic data after a short delay. */
    Normal,

    /** Like Normal, but every call takes several seconds (skeletons, cancellation). */
    Slow,

    /** Lists come back empty, counts are zero. Single items still open. */
    Empty,

    /** Reads fail with Offline. Actions fail once, then succeed on retry, then fail once again. */
    Error,

    /** Reads and actions fail with Forbidden. */
    NoPermission,
}

/** The controls behind the Demo screen. Bound in Koin by [fakeDataModule]. */
interface DemoController {
    val scenario: StateFlow<Scenario>

    fun setScenario(scenario: Scenario)

    /** A new pending web sign-in request (60 s) plus its notification. Its number is [currentWebSignInNumber]. False when web sign-in is off. */
    fun simulateWebSignIn(): Boolean

    /** Adds the next canned notification (rotating through several kinds). */
    fun simulateNotification()

    /** The two-digit number the computer shows for the latest pending request; null when none is pending. */
    val currentWebSignInNumber: StateFlow<String?>

    /** Forgets the saved signature, to try the "no signature yet" paths. */
    fun clearSavedSignature()

    /** Restores the seeded data. Keeps the signed-in user and the scenario. */
    fun reset()
}

/** How long a call takes. Tests use [None]. */
fun interface Latency {
    fun delayFor(scenario: Scenario): Duration

    companion object {
        val None = Latency { Duration.ZERO }

        /** 300 to 700 ms, several seconds for [Scenario.Slow]. */
        fun realistic(random: Random = Random.Default) = Latency { scenario ->
            if (scenario == Scenario.Slow) random.nextLong(2500, 4500).milliseconds else random.nextLong(300, 700).milliseconds
        }
    }
}

class FakeConfig(
    val latency: Latency = Latency.realistic(),
    val timeZone: TimeZone = TimeZoneContext.System.currentTimeZone(),
    /** Delay before a simulated chat reply arrives; also scaled by [latency] being None in tests. */
    val chatReplyDelay: Duration = 1800.milliseconds,
)
