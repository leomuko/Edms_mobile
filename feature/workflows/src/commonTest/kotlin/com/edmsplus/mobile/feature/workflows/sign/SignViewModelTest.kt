package com.edmsplus.mobile.feature.workflows.sign

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.profile.StrokePoint
import com.edmsplus.mobile.core.domain.workflows.WorkflowType
import com.edmsplus.mobile.core.platform.BiometricAvailability
import com.edmsplus.mobile.core.platform.BiometricResult
import com.edmsplus.mobile.feature.workflows.FakeBiometrics
import com.edmsplus.mobile.feature.workflows.FakeDocuments
import com.edmsplus.mobile.feature.workflows.FakeRenderer
import com.edmsplus.mobile.feature.workflows.FakeSession
import com.edmsplus.mobile.feature.workflows.FakeSignatures
import com.edmsplus.mobile.feature.workflows.FakeWorkflows
import com.edmsplus.mobile.feature.workflows.document
import com.edmsplus.mobile.feature.workflows.signature.OneTimeSignatureHolder
import com.edmsplus.mobile.feature.workflows.workflow
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

private val PROMPT = ConfirmPrompt("Confirm", null)

@OptIn(ExperimentalCoroutinesApi::class)
class SignViewModelTest {
    private val twoDocuments = workflow(
        id = "wf-two",
        type = WorkflowType.ESIGN,
        attachments = listOf(document("a", needsSignature = true), document("b", needsSignature = true), document("c")),
    )
    private val repo = FakeWorkflows(twoDocuments)
    private val signatures = FakeSignatures()
    private val renderer = FakeRenderer()
    private val biometrics = FakeBiometrics()
    private val oneTime = OneTimeSignatureHolder()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = SignViewModel(
        workflowId = twoDocuments.id,
        workflows = repo,
        signatures = signatures,
        documents = FakeDocuments(),
        pdfRenderer = renderer,
        biometrics = biometrics,
        oneTime = oneTime,
        session = FakeSession(),
    )

    private fun SignViewModel.placeAndSign() {
        onAction(SignAction.PresetSelected(PlacementPreset.BottomRight))
        onAction(SignAction.SignClicked(PROMPT))
        onAction(SignAction.ConfirmSign)
    }

    @Test
    fun `only the documents that need the signature are queued and the first opens`() = runTest {
        val vm = viewModel()
        val state = vm.state.value
        assertEquals(listOf(FileId("a"), FileId("b")), state.targets.map { it.fileId })
        assertEquals(SignSetup.Ready, state.setup)
        assertIs<SignDocumentState.Ready>(state.document)
        assertEquals(1, state.page)
        assertNull(state.box)
        assertEquals(3, state.pageCount)
    }

    @Test
    fun `nothing to sign when it is not the user's turn`() = runTest {
        repo.current.value = LoadState.Content(workflow(type = WorkflowType.ESIGN, awaiting = false, attachments = listOf(document("a", needsSignature = true))))
        assertEquals(SignSetup.NothingToSign, viewModel().state.value.setup)
    }

    @Test
    fun `a signature that fails to load says why`() = runTest {
        signatures.savedFlow.value = LoadState.Failed(DataError.Offline)
        assertEquals(SignatureState.Failed(DataError.Offline), viewModel().state.value.signature)
    }

    @Test
    fun `losing the connection keeps the page and the placed signature`() = runTest {
        val vm = viewModel()
        vm.onAction(SignAction.PageSelected(2))
        vm.onAction(SignAction.PresetSelected(PlacementPreset.BottomRight))
        val before = vm.state.value
        signatures.savedFlow.value = LoadState.Failed(DataError.Offline)
        vm.onAction(SignAction.Retry)
        assertNotNull(before.box)
        assertEquals(before, vm.state.value)
    }

    @Test
    fun `retry after the signature failed leaves the open document alone`() = runTest {
        val saved = signatures.savedFlow.value
        signatures.savedFlow.value = LoadState.Failed(DataError.Offline)
        val vm = viewModel()
        signatures.savedFlow.value = saved
        vm.onAction(SignAction.Retry)
        assertIs<SignatureState.Ready>(vm.state.value.signature)
        assertEquals(1, renderer.opened.size)
    }

    @Test
    fun `a failed load is reported and retry loads again`() = runTest {
        repo.current.value = LoadState.Failed(DataError.Offline)
        val vm = viewModel()
        assertEquals(SignSetup.Failed(DataError.Offline), vm.state.value.setup)
        repo.current.value = LoadState.Content(twoDocuments)
        vm.onAction(SignAction.Retry)
        assertEquals(SignSetup.Ready, vm.state.value.setup)
    }

    @Test
    fun `two documents sign one after the other and the flow finishes after the second`() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.placeAndSign()
            assertEquals(SignEffect.DocumentSigned(1, 2), awaitItem())
            assertEquals(1, vm.state.value.index)
            assertEquals(SignPhase.Editing, vm.state.value.phase)
            // The next document starts fresh: first page, nothing placed yet.
            assertEquals(1, vm.state.value.page)
            assertNull(vm.state.value.box)
            assertTrue(renderer.opened[0].closed)

            vm.placeAndSign()
            assertEquals(SignEffect.DocumentSigned(2, 2), awaitItem())
            assertEquals(SignPhase.Finished, vm.state.value.phase)
        }
        assertEquals(listOf(FileId("a"), FileId("b")), repo.signCalls.map { it.first })
        assertTrue(repo.signCalls.all { it.second.isValid })
    }

    @Test
    fun `the page and options are sent as chosen`() = runTest {
        val vm = viewModel()
        vm.onAction(SignAction.PageSelected(3))
        vm.onAction(SignAction.IncludeDateChanged(false))
        vm.placeAndSign()
        assertEquals(3, repo.signCalls.single().second.page)
        assertEquals(false, repo.signOptions.single().includeDate)
        assertEquals(true, repo.signOptions.single().includeName)
    }

    @Test
    fun `moving to another page keeps the signature inside it and clamps the page number`() = runTest {
        val vm = viewModel()
        vm.onAction(SignAction.PresetSelected(PlacementPreset.BottomRight))
        vm.onAction(SignAction.PageSelected(99))
        assertEquals(3, vm.state.value.page)
        vm.onAction(SignAction.PageSelected(-4))
        assertEquals(1, vm.state.value.page)
        assertNotNull(vm.state.value.box)
    }

    @Test
    fun `signing needs a placement`() = runTest {
        val vm = viewModel()
        vm.onAction(SignAction.SignClicked(PROMPT))
        assertEquals(SignPhase.Editing, vm.state.value.phase)
        assertTrue(repo.signCalls.isEmpty())
    }

    @Test
    fun `a double tap on confirm signs once`() = runTest {
        repo.signGate = CompletableDeferred()
        val vm = viewModel()
        vm.onAction(SignAction.PresetSelected(PlacementPreset.Center))
        vm.onAction(SignAction.SignClicked(PROMPT))
        assertEquals(SignPhase.Confirming, vm.state.value.phase)
        vm.onAction(SignAction.ConfirmSign)
        vm.onAction(SignAction.ConfirmSign)
        vm.onAction(SignAction.SignClicked(PROMPT))
        assertEquals(1, repo.signCalls.size)
        assertEquals(SignPhase.Signing, vm.state.value.phase)

        // The page is locked while it signs.
        vm.onAction(SignAction.Dragged(0.2f, 0.2f))
        assertEquals(PlacementMath.preset(PlacementPreset.Center, PlacementMath.DEFAULT_WIDTH, vm.state.value.placementAspect), vm.state.value.box)
        repo.signGate?.complete(Unit)
    }

    @Test
    fun `a conflict keeps the placement and options`() = runTest {
        repo.signResults += DataResult.Failure(DataError.Conflict)
        val vm = viewModel()
        vm.onAction(SignAction.IncludeNameChanged(false))
        vm.placeAndSign()
        val state = vm.state.value
        assertEquals(SignFailure.Conflict, state.failure)
        assertEquals(SignPhase.Editing, state.phase)
        assertNotNull(state.box)
        assertEquals(false, state.options.includeName)
        assertEquals(0, state.index)
    }

    @Test
    fun `offline and forbidden failures keep the placement and can be tried again`() = runTest {
        repo.signResults += DataResult.Failure(DataError.Offline)
        repo.signResults += DataResult.Failure(DataError.Forbidden)
        val vm = viewModel()
        vm.placeAndSign()
        assertEquals(SignFailure.Offline, vm.state.value.failure)
        val box = vm.state.value.box
        vm.onAction(SignAction.SignClicked(PROMPT))
        vm.onAction(SignAction.ConfirmSign)
        assertEquals(SignFailure.Forbidden, vm.state.value.failure)
        assertEquals(box, vm.state.value.box)
        vm.onAction(SignAction.DismissFailure)
        assertNull(vm.state.value.failure)
    }

    @Test
    fun `a missing signature opens the creator once and blocks signing`() = runTest {
        signatures.savedFlow.value = LoadState.Content(null)
        val vm = viewModel()
        vm.effects.test {
            assertEquals(SignEffect.CreateSignature, awaitItem())
            // Saving one later makes signing possible without asking again.
            signatures.savedFlow.value = LoadState.Content(null)
            expectNoEvents()
        }
        assertEquals(SignatureState.Missing, vm.state.value.signature)
        vm.onAction(SignAction.PresetSelected(PlacementPreset.Center))
        assertEquals(false, vm.state.value.canSign)
    }

    @Test
    fun `the new signature is picked up when the creator returns`() = runTest {
        signatures.savedFlow.value = LoadState.Content(null)
        val vm = viewModel()
        signatures.savedFlow.value = FakeSignatures().savedFlow.value
        assertIs<SignatureState.Ready>(vm.state.value.signature)
    }

    @Test
    fun `with biometrics the prompt replaces the confirm step and cancelling signs nothing`() = runTest {
        biometrics.availability = BiometricAvailability.Available
        biometrics.result = BiometricResult.Cancelled
        val vm = viewModel()
        vm.onAction(SignAction.PresetSelected(PlacementPreset.Center))
        vm.onAction(SignAction.SignClicked(PROMPT))
        assertEquals(1, biometrics.prompts)
        assertEquals(SignPhase.Editing, vm.state.value.phase)
        assertNull(vm.state.value.failure)
        assertTrue(repo.signCalls.isEmpty())

        biometrics.result = BiometricResult.Success
        vm.onAction(SignAction.SignClicked(PROMPT))
        assertEquals(1, repo.signCalls.size)
    }

    @Test
    fun `a failed biometric check is reported and nothing is signed`() = runTest {
        biometrics.availability = BiometricAvailability.Available
        biometrics.result = BiometricResult.Failed("no match")
        val vm = viewModel()
        vm.onAction(SignAction.PresetSelected(PlacementPreset.Center))
        vm.onAction(SignAction.SignClicked(PROMPT))
        assertEquals(SignFailure.NotConfirmed, vm.state.value.failure)
        assertTrue(repo.signCalls.isEmpty())
    }

    @Test
    fun `a missing signature on the server is reported as such`() = runTest {
        repo.signResults += DataResult.Failure(DataError.Validation(mapOf("signature" to "Create your signature first")))
        val vm = viewModel()
        vm.placeAndSign()
        assertEquals(SignFailure.SignatureMissing, vm.state.value.failure)
    }

    @Test
    fun `biometrics that turn out unavailable ask for the confirm step instead of signing silently`() = runTest {
        biometrics.availability = BiometricAvailability.Available
        biometrics.result = BiometricResult.Unavailable(BiometricAvailability.NotEnrolled)
        val vm = viewModel()
        vm.onAction(SignAction.PresetSelected(PlacementPreset.Center))
        vm.onAction(SignAction.SignClicked(PROMPT))
        assertEquals(SignPhase.Confirming, vm.state.value.phase)
        assertTrue(repo.signCalls.isEmpty())

        vm.onAction(SignAction.ConfirmSign)
        assertEquals(1, repo.signCalls.size)
    }

    @Test
    fun `a one-time signature signs every document of the session and is dropped at the end`() = runTest {
        val once = SignatureArtwork.Drawn(listOf(listOf(StrokePoint(0.1f, 0.2f), StrokePoint(0.9f, 0.7f))))
        signatures.savedFlow.value = LoadState.Content(null)
        val vm = viewModel()
        oneTime.set(once)
        assertIs<SignatureState.Ready>(vm.state.value.signature)
        assertTrue(vm.state.value.canSign.not())

        vm.placeAndSign()
        vm.placeAndSign()

        assertEquals(listOf<SignatureArtwork?>(once, once), repo.signOneTime)
        assertEquals(SignPhase.Finished, vm.state.value.phase)
        assertNull(oneTime.artwork.value)
    }

    @Test
    fun `without a one-time signature the saved one is used`() = runTest {
        val vm = viewModel()
        vm.placeAndSign()
        assertEquals(listOf<SignatureArtwork?>(null), repo.signOneTime)
    }

    @Test
    fun `the caption lines follow the options and are part of what is signed`() = runTest {
        val vm = viewModel()
        assertEquals(2, vm.state.value.captionLines)
        vm.onAction(SignAction.PresetSelected(PlacementPreset.BottomRight))
        val withBoth = vm.state.value
        vm.placeAndSign()
        val both = repo.signCalls.last().second
        assertEquals(PlacementMath.height(withBoth.box!!.width, withBoth.placementAspect), both.height, 0.0001f)

        vm.onAction(SignAction.IncludeNameChanged(false))
        vm.onAction(SignAction.IncludeDateChanged(false))
        assertEquals(0, vm.state.value.captionLines)
        vm.placeAndSign()
        assertTrue(repo.signCalls.last().second.height < both.height)
    }

    @Test
    fun `adding a caption line at the bottom edge keeps the box inside the page`() = runTest {
        val vm = viewModel()
        vm.onAction(SignAction.IncludeNameChanged(false))
        vm.onAction(SignAction.IncludeDateChanged(false))
        vm.onAction(SignAction.PlaceAt(0.5f, 1f))
        vm.onAction(SignAction.IncludeNameChanged(true))
        vm.onAction(SignAction.IncludeDateChanged(true))
        val state = vm.state.value
        assertTrue(PlacementMath.toPlacement(1, state.box!!, state.placementAspect).isValid)
    }

    @Test
    fun `larger is disabled at the limit`() = runTest {
        val vm = viewModel()
        assertEquals(false, vm.state.value.canGrow)
        vm.onAction(SignAction.PresetSelected(PlacementPreset.BottomRight))
        repeat(10) { vm.onAction(SignAction.Resized(PlacementMath.SIZE_STEP)) }
        assertEquals(false, vm.state.value.canGrow)
        assertTrue(vm.state.value.canShrink)
    }

    @Test
    fun `the confirm step knows the signature is one-time`() = runTest {
        val vm = viewModel()
        assertEquals(false, vm.state.value.isOneTime)
        oneTime.set(SignatureArtwork.Drawn(listOf(listOf(StrokePoint(0.1f, 0.2f)))))
        assertTrue(vm.state.value.isOneTime)
    }
}
