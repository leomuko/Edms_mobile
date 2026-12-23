package com.edmsplus.mobile.core.datafake.workflows

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.error
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.profile.StrokePoint
import com.edmsplus.mobile.core.domain.workflows.SignaturePlacement
import com.edmsplus.mobile.core.domain.workflows.StageDecision
import com.edmsplus.mobile.core.domain.workflows.WorkflowScope
import com.edmsplus.mobile.core.domain.workflows.WorkflowStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

private val ONE = WorkflowId("wf-esign-one")
private val TWO = WorkflowId("wf-esign-two")
private val PLACEMENT = SignaturePlacement(page = 1, x = 0.1f, y = 0.7f, width = 0.25f, height = 0.1f)

class WorkflowSigningTest {
    @Test
    fun `a workflow with one document completes when it is signed`() = runTest {
        val env = Env(this, backgroundScope)
        val workflow = env.workflows.workflow(ONE).content()
        val document = workflow.documentsNeedingMySignature.single()

        val signed = env.workflows.signDocument(ONE, document.file.fileId, PLACEMENT).value()

        assertEquals(WorkflowStatus.COMPLETED, signed.status)
        assertTrue(signed.attachments.single().signed)
        assertFalse(env.workflows.workflows(WorkflowScope.MY_ACTION).content().items.any { it.id == ONE })
    }

    @Test
    fun `a workflow with two documents waits for both`() = runTest {
        val env = Env(this, backgroundScope)
        val documents = env.workflows.workflow(TWO).content().documentsNeedingMySignature
        assertEquals(2, documents.size)

        val afterFirst = env.workflows.signDocument(TWO, documents[0].file.fileId, PLACEMENT).value()
        assertTrue(afterFirst.viewer.awaitingAction)
        assertEquals(1, afterFirst.documentsNeedingMySignature.size)
        assertEquals(WorkflowStatus.IN_PROGRESS, afterFirst.status)

        val afterSecond = env.workflows.signDocument(TWO, documents[1].file.fileId, PLACEMENT).value()
        assertEquals(WorkflowStatus.COMPLETED, afterSecond.status)
        assertFalse(afterSecond.viewer.awaitingAction)
    }

    @Test
    fun `e-sign cannot be approved before every document is signed`() = runTest {
        val env = Env(this, backgroundScope)
        val error = env.workflows.act(TWO, 2, StageDecision.Approve()).error()
        assertIs<DataError.Validation>(error)
        assertEquals(setOf("documents"), error.fields.keys)
    }

    @Test
    fun `a bad placement or a missing signature or the wrong document is refused`() = runTest {
        val env = Env(this, backgroundScope)
        val file = env.workflows.workflow(ONE).content().documentsNeedingMySignature.single().file.fileId
        assertEquals(setOf("placement"), (env.workflows.signDocument(ONE, file, SignaturePlacement(1, 0.9f, 0.9f, 0.3f, 0.3f)).error() as DataError.Validation).fields.keys)
        assertEquals(setOf("placement"), (env.workflows.signDocument(ONE, file, SignaturePlacement(0, 0.1f, 0.1f, 0.3f, 0.1f)).error() as DataError.Validation).fields.keys)
        assertEquals(DataError.NotFound, env.workflows.signDocument(ONE, FileId("nope"), PLACEMENT).error())
        val questionnaire = env.workflows.workflow(TWO).content().attachments.first { !it.needsSignature }.file.fileId
        assertIs<DataError.Validation>(env.workflows.signDocument(TWO, questionnaire, PLACEMENT).error())

        env.demo.clearSavedSignature()
        assertEquals(setOf("signature"), (env.workflows.signDocument(ONE, file, PLACEMENT).error() as DataError.Validation).fields.keys)
    }

    @Test
    fun `signing is refused when it is not the user's turn`() = runTest {
        val env = Env(this, backgroundScope)
        val file = env.workflows.workflow(WorkflowId("wf-audit")).content().attachments.single().file.fileId
        assertEquals(DataError.Forbidden, env.workflows.signDocument(WorkflowId("wf-audit"), file, PLACEMENT).error())
    }

    @Test
    fun `a one-time signature signs without a saved signature and saves nothing`() = runTest {
        val env = Env(this, backgroundScope)
        val file = env.workflows.workflow(ONE).content().documentsNeedingMySignature.single().file.fileId
        env.demo.clearSavedSignature()
        val once = SignatureArtwork.Drawn(listOf(listOf(StrokePoint(0.1f, 0.2f), StrokePoint(0.8f, 0.6f))))

        val signed = env.workflows.signDocument(ONE, file, PLACEMENT, oneTimeSignature = once).value()

        assertEquals(WorkflowStatus.COMPLETED, signed.status)
        assertEquals(null, env.signature.saved().content())
    }

    @Test
    fun `an empty one-time signature is refused`() = runTest {
        val env = Env(this, backgroundScope)
        val file = env.workflows.workflow(ONE).content().documentsNeedingMySignature.single().file.fileId
        val empty = SignatureArtwork.Drawn(listOf(emptyList()))
        val error = env.workflows.signDocument(ONE, file, PLACEMENT, oneTimeSignature = empty).error()
        assertEquals(setOf("signature"), (error as DataError.Validation).fields.keys)
    }
}
