package com.edmsplus.mobile.feature.workflows.signature

import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.profile.StrokePoint
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.feature.workflows.workflowsModule
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.koin.dsl.koinApplication

class OneTimeSignatureHolderTest {
    @Test
    fun isGoneWhenTheOwnerChanges() {
        val holder = OneTimeSignatureHolder()
        holder.set(SignatureArtwork.Drawn(listOf(listOf(StrokePoint(0.1f, 0.2f)))))
        holder.onOwnerChanged(from = null, to = null)
        assertNull(holder.artwork.value)
    }

    @Test
    fun theShellCanReachIt() {
        val koin = koinApplication { modules(workflowsModule) }.koin
        assertTrue(koin.get<OneTimeSignatureHolder>() in koin.getAll<SessionBound>())
    }
}
