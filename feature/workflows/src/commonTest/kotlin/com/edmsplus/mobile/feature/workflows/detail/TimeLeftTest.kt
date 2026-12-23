package com.edmsplus.mobile.feature.workflows.detail

import com.edmsplus.mobile.feature.workflows.T0
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class TimeLeftTest {
    @Test
    fun `lateness counts whole days`() {
        assertEquals(TimeLeft(3, TimeUnitLeft.Days, late = true), timeLeft(T0 - 3.days - 20.hours, T0))
        assertEquals(TimeLeft(21, TimeUnitLeft.Days, late = true), timeLeft(T0 - 21.days, T0))
    }

    @Test
    fun `time left rounds to the nearest day`() {
        assertEquals(TimeLeft(5, TimeUnitLeft.Days, late = false), timeLeft(T0 + 5.days - 1.seconds, T0))
        assertEquals(TimeLeft(1, TimeUnitLeft.Days, late = false), timeLeft(T0 + 25.hours, T0))
    }

    @Test
    fun `under a day is in hours and under an hour in minutes, never zero`() {
        assertEquals(TimeLeft(5, TimeUnitLeft.Hours, late = false), timeLeft(T0 + 5.hours, T0))
        assertEquals(TimeLeft(5, TimeUnitLeft.Minutes, late = false), timeLeft(T0 + 5.minutes - 1.seconds, T0))
        assertEquals(TimeLeft(1, TimeUnitLeft.Minutes, late = true), timeLeft(T0 - 10.seconds, T0))
    }
}
