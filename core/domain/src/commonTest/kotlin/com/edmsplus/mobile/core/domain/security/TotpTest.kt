package com.edmsplus.mobile.core.domain.security

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class TotpTest {
    private val secret = "12345678901234567890".encodeToByteArray()

    /** RFC 6238 appendix B, SHA-1 column. */
    @Test
    fun `matches the RFC 6238 test vectors`() {
        val vectors = mapOf(
            59L to "94287082",
            1111111109L to "07081804",
            1111111111L to "14050471",
            1234567890L to "89005924",
            2000000000L to "69279037",
            20000000000L to "65353130",
        )
        for ((time, expected) in vectors) assertEquals(expected, Totp.generate(secret, time, digits = 8), "t=$time")
    }

    @Test
    fun `six digits are the last six of the eight digit code`() {
        assertEquals("287082", Totp.generate(secret, 59))
        assertEquals("081804", Totp.generate(secret, 1111111109))
    }

    @Test
    fun `the code is stable inside a period and changes in the next`() {
        assertEquals(Totp.generate(secret, 60), Totp.generate(secret, 89))
        assertNotEquals(Totp.generate(secret, 89), Totp.generate(secret, 90))
    }

    @Test
    fun `seconds remaining counts down inside the period`() {
        assertEquals(30, Totp.secondsRemaining(60))
        assertEquals(1, Totp.secondsRemaining(89))
        assertEquals(29, Totp.secondsRemaining(61))
    }

    @Test
    fun `digits outside 6 to 9 are refused`() {
        assertFailsWith<IllegalArgumentException> { Totp.generate(secret, 0, digits = 5) }
    }

    @Test
    fun `base32 decodes the RFC 4648 vectors and ignores case padding and spaces`() {
        assertContentEquals("foobar".encodeToByteArray(), Base32.decode("MZXW6YTBOI======"))
        assertContentEquals("foob".encodeToByteArray(), Base32.decode("mzxw 6yq"))
        assertContentEquals(secret, Base32.decode("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"))
    }
}
