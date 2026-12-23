package com.edmsplus.mobile.core.datafake.profile

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.error
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.profile.StrokePoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class SignatureTest {
    private val ink = SignatureArtwork.Drawn(listOf(listOf(StrokePoint(0.1f, 0.5f), StrokePoint(0.5f, 0.4f), StrokePoint(0.9f, 0.6f))))

    @Test
    fun `replacing a saved signature needs the e-mailed code`() = runTest {
        val env = Env(this, backgroundScope)
        assertNotNull(env.signature.saved().content())
        assertEquals(setOf("code"), (env.signature.save(ink, null).error() as DataError.Validation).fields.keys)
        assertEquals(setOf("code"), (env.signature.save(ink, "000000").error() as DataError.Validation).fields.keys)
        env.signature.requestChangeCode().value()
        assertEquals(ink, env.signature.save(ink, "123456").value().artwork)
        assertEquals(ink, env.signature.saved().content()?.artwork)
    }

    @Test
    fun `the first signature needs no code and an empty one is refused`() = runTest {
        val env = Env(this, backgroundScope)
        env.demo.clearSavedSignature()
        assertNull(env.signature.saved().content())
        assertEquals(setOf("signature"), (env.signature.save(SignatureArtwork.Drawn(emptyList()), null).error() as DataError.Validation).fields.keys)
        assertIs<SignatureArtwork.Drawn>(env.signature.save(ink, null).value().artwork)
    }
}
